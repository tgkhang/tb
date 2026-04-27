package com.digitalbank.onboarding.application;

import com.digitalbank.onboarding.domain.DocumentRefs;
import com.digitalbank.onboarding.domain.OnboardingSession;
import com.digitalbank.onboarding.domain.OnboardingStatus;
import com.digitalbank.onboarding.domain.SessionStateHistory;
import com.digitalbank.onboarding.infrastructure.http.CisServiceClient;
import com.digitalbank.onboarding.infrastructure.http.ComplianceServiceClient;
import com.digitalbank.onboarding.infrastructure.http.DocumentServiceClient;
import com.digitalbank.onboarding.infrastructure.http.IdvServiceClient;
import com.digitalbank.onboarding.infrastructure.kafka.OnboardingKafkaProducer;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountRequestedEvent;
import com.digitalbank.onboarding.infrastructure.kafka.events.OnboardingStatusChangedEvent;
import com.digitalbank.onboarding.infrastructure.persistence.OnboardingSessionRepository;
import com.digitalbank.onboarding.infrastructure.persistence.SessionStateHistoryRepository;
import com.digitalbank.onboarding.web.dto.CreateSessionRequest;
import com.digitalbank.onboarding.web.dto.PersonalDetailsRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class OnboardingSessionService {

    private static final Logger log = LoggerFactory.getLogger(OnboardingSessionService.class);

    private final OnboardingSessionRepository sessionRepo;
    private final SessionStateHistoryRepository historyRepo;
    private final DocumentServiceClient documentClient;
    private final IdvServiceClient idvClient;
    private final CisServiceClient cisClient;
    private final ComplianceServiceClient complianceClient;
    private final OnboardingKafkaProducer kafkaProducer;

    public OnboardingSessionService(OnboardingSessionRepository sessionRepo,
                                     SessionStateHistoryRepository historyRepo,
                                     DocumentServiceClient documentClient,
                                     IdvServiceClient idvClient,
                                     CisServiceClient cisClient,
                                     ComplianceServiceClient complianceClient,
                                     OnboardingKafkaProducer kafkaProducer) {
        this.sessionRepo = sessionRepo;
        this.historyRepo = historyRepo;
        this.documentClient = documentClient;
        this.idvClient = idvClient;
        this.cisClient = cisClient;
        this.complianceClient = complianceClient;
        this.kafkaProducer = kafkaProducer;
    }

    @Transactional
    public OnboardingSession createSession(CreateSessionRequest request, String idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = sessionRepo.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Returning existing session for idempotency key={}", idempotencyKey);
                return existing.get();
            }
        }

        var session = OnboardingSession.create(UUID.randomUUID(), UUID.randomUUID(), idempotencyKey);
        MDC.put("sessionId", session.getId().toString());
        MDC.put("correlationId", session.getCorrelationId().toString());

        log.info("Creating new onboarding session status={}", session.getStatus());
        transition(session, OnboardingStatus.DETAILS_PENDING, "Session created");
        return sessionRepo.save(session);
    }

    @Transactional
    public OnboardingSession submitDetails(UUID sessionId, PersonalDetailsRequest request) {
        var session = getSession(sessionId);
        session.setFirstName(request.firstName());
        session.setLastName(request.lastName());
        session.setDateOfBirth(request.dateOfBirth());
        session.setEmail(request.email());
        session.setPhone(request.phone());

        log.info("Personal details submitted sessionId={}", sessionId);
        transition(session, OnboardingStatus.DOCS_UPLOADED, "Details submitted");
        return sessionRepo.save(session);
    }

    @Transactional
    public OnboardingSession triggerIdentityVerification(UUID sessionId) {
        var session = getSession(sessionId);
        transition(session, OnboardingStatus.IDENTITY_CHECKING, "IDV started");
        sessionRepo.save(session);

        try {
            var idFrontRef = documentClient.uploadDocument(sessionId, session.getCorrelationId(), "ID_FRONT", new byte[0]);
            var idBackRef  = documentClient.uploadDocument(sessionId, session.getCorrelationId(), "ID_BACK",  new byte[0]);
            var selfieRef  = documentClient.uploadDocument(sessionId, session.getCorrelationId(), "SELFIE",   new byte[0]);
            session.setDocumentRefs(new DocumentRefs(idFrontRef, idBackRef, selfieRef));

            var result = idvClient.verify(sessionId, session.getCorrelationId(), idFrontRef, idBackRef, selfieRef);
            log.info("IDV result={} sessionId={}", result.verificationStatus(), sessionId);

            if (result.isVerified()) {
                var customerResp = cisClient.createCustomer(
                        sessionId, session.getCorrelationId(),
                        session.getFirstName(), session.getLastName(),
                        session.getDateOfBirth(), session.getEmail());
                session.setCustomerId(customerResp.customerId());
                session.setCustomerRef(customerResp.customerRef());
                transition(session, OnboardingStatus.COMPLIANCE_PENDING, "IDV passed, customer created");

                // Fire-and-continue: do not block on compliance result
                complianceClient.triggerCheck(sessionId, session.getCorrelationId(), customerResp.customerId());

                kafkaProducer.publishAccountRequested(new AccountRequestedEvent(
                        UUID.randomUUID(),
                        sessionId,
                        session.getCorrelationId(),
                        customerResp.customerId(),
                        customerResp.customerRef(),
                        sessionId.toString(),
                        Instant.now()));
                transition(session, OnboardingStatus.ACCOUNT_CREATING, "Compliance triggered, account creation requested");

            } else if (result.isTerminalFailure()) {
                // FACE_MISMATCH, DOCUMENT_EXPIRED, LIVENESS_FAILED — cannot proceed
                session.setFailureReason(result.verificationStatus());
                transition(session, OnboardingStatus.IDV_FAILED, "IDV failed: " + result.verificationStatus());

            } else if (result.isLowQuality()) {
                // Image quality too low — let the customer re-upload; revert to DOCS_UPLOADED
                log.warn("IDV LOW_QUALITY sessionId={} — returning to DOCS_UPLOADED for re-upload", sessionId);
                session.setFailureReason("LOW_QUALITY");
                transition(session, OnboardingStatus.DOCS_UPLOADED, "IDV low quality — re-upload required");

            } else if (result.needsManualReview()) {
                session.setFailureReason("NEEDS_MANUAL_REVIEW");
                transition(session, OnboardingStatus.NEEDS_REVIEW, "IDV needs manual review");

            } else {
                // Unknown status — treat as needs review rather than hard fail
                log.warn("Unknown IDV status={} sessionId={} — routing to NEEDS_REVIEW", result.verificationStatus(), sessionId);
                session.setFailureReason(result.verificationStatus());
                transition(session, OnboardingStatus.NEEDS_REVIEW, "Unknown IDV status");
            }
        } catch (Exception e) {
            log.error("Unexpected error during identity verification sessionId={}", sessionId, e);
            session.setFailureReason(e.getMessage());
            transition(session, OnboardingStatus.FAILED, "Unexpected error: " + e.getMessage());
        }

        return sessionRepo.save(session);
    }

    @Transactional
    public void handleAccountOpened(UUID sessionId, String accountNumber) {
        var session = getSession(sessionId);
        session.setAccountNumber(accountNumber);
        transition(session, OnboardingStatus.COMPLETE, "Account opened");
        sessionRepo.save(session);
    }

    @Transactional
    public void handleAccountFailed(UUID sessionId, String failureReason, boolean retryable) {
        var session = getSession(sessionId);
        session.setFailureReason(failureReason);
        if (retryable) {
            // Retries exhausted but recoverable via DLQ replay — ops can re-trigger
            transition(session, OnboardingStatus.ACCOUNT_CREATION_PENDING, "Account creation failed, retryable: " + failureReason);
        } else {
            // Permanent failure (e.g. DUPLICATE_ACCOUNT, VALIDATION_ERROR)
            transition(session, OnboardingStatus.FAILED, "Account creation permanently failed: " + failureReason);
        }
        sessionRepo.save(session);
    }

    @Transactional(readOnly = true)
    public OnboardingSession getSession(UUID sessionId) {
        return sessionRepo.findById(sessionId)
                .orElseThrow(() -> new SessionNotFoundException(sessionId));
    }

    private void transition(OnboardingSession session, OnboardingStatus newStatus, String reason) {
        var oldStatus = session.getStatus();
        log.info("State transition sessionId={} {} -> {} reason={}",
                session.getId(), oldStatus, newStatus, reason);
        session.transitionTo(newStatus);
        historyRepo.save(SessionStateHistory.record(session.getId(), oldStatus, newStatus, reason));
        kafkaProducer.publishStatusChanged(new OnboardingStatusChangedEvent(
                UUID.randomUUID(),
                session.getId(),
                session.getCorrelationId(),
                session.getCustomerId(),
                oldStatus,
                newStatus,
                session.getAccountNumber(),
                Instant.now()));
    }
}
