package com.digitalbank.onboarding.application;

import com.digitalbank.onboarding.TestDataBuilder;
import com.digitalbank.onboarding.domain.OnboardingStatus;
import com.digitalbank.onboarding.infrastructure.http.CisServiceClient;
import com.digitalbank.onboarding.infrastructure.http.ComplianceServiceClient;
import com.digitalbank.onboarding.infrastructure.http.DocumentServiceClient;
import com.digitalbank.onboarding.infrastructure.http.IdvServiceClient;
import com.digitalbank.onboarding.infrastructure.kafka.OnboardingKafkaProducer;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountRequestedEvent;
import com.digitalbank.onboarding.infrastructure.kafka.events.OnboardingStatusChangedEvent;
import com.digitalbank.onboarding.infrastructure.persistence.OnboardingSessionRepository;
import com.digitalbank.onboarding.infrastructure.persistence.SessionStateHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingSessionServiceTest {

    @Mock OnboardingSessionRepository sessionRepo;
    @Mock SessionStateHistoryRepository historyRepo;
    @Mock DocumentServiceClient documentClient;
    @Mock IdvServiceClient idvClient;
    @Mock CisServiceClient cisClient;
    @Mock ComplianceServiceClient complianceClient;
    @Mock OnboardingKafkaProducer kafkaProducer;

    private OnboardingSessionService service;

    @BeforeEach
    void setUp() {
        service = new OnboardingSessionService(sessionRepo, historyRepo,
                documentClient, idvClient, cisClient, complianceClient, kafkaProducer);
    }

    @Test
    void createSession_transitionsToDetailsPending() {
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var session = service.createSession(TestDataBuilder.createSessionRequest(), "idem-key-1");

        assertThat(session.getStatus()).isEqualTo(OnboardingStatus.DETAILS_PENDING);

        var captor = ArgumentCaptor.forClass(OnboardingStatusChangedEvent.class);
        verify(kafkaProducer).publishStatusChanged(captor.capture());
        var event = captor.getValue();
        assertThat(event.eventId()).isNotNull();
        assertThat(event.newState()).isEqualTo(OnboardingStatus.DETAILS_PENDING);
        assertThat(event.previousState()).isEqualTo(OnboardingStatus.INITIATED);
        assertThat(event.sessionId()).isEqualTo(session.getId());
    }

    @Test
    void createSession_returnsExistingForDuplicateIdempotencyKey() {
        var existing = TestDataBuilder.aSession();
        when(sessionRepo.findByIdempotencyKey("idem-key-1")).thenReturn(Optional.of(existing));

        var result = service.createSession(TestDataBuilder.createSessionRequest(), "idem-key-1");

        assertThat(result).isSameAs(existing);
        verify(sessionRepo, never()).save(any());
        verifyNoInteractions(kafkaProducer);
    }

    @Test
    void submitDetails_transitionsToDocsUploaded() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DETAILS_PENDING);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.submitDetails(session.getId(), TestDataBuilder.personalDetails());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.DOCS_UPLOADED);
        assertThat(result.getFirstName()).isEqualTo("John");
    }

    @Test
    void triggerIdentityVerification_happyPath_transitionsToAccountCreating() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");
        var customerId = UUID.randomUUID();

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref-" + UUID.randomUUID());
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("VERIFIED"));
        when(cisClient.createCustomer(any(), any(), any(), any(), any(), any()))
                .thenReturn(new CisServiceClient.CreateCustomerResponse(customerId, "CUST-001"));

        var result = service.triggerIdentityVerification(session.getId());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.ACCOUNT_CREATING);
        assertThat(result.getCustomerId()).isEqualTo(customerId);
        assertThat(result.getCustomerRef()).isEqualTo("CUST-001");

        // account.requested event must carry customerRef and eventId
        var captor = ArgumentCaptor.forClass(AccountRequestedEvent.class);
        verify(kafkaProducer).publishAccountRequested(captor.capture());
        var requested = captor.getValue();
        assertThat(requested.eventId()).isNotNull();
        assertThat(requested.customerRef()).isEqualTo("CUST-001");
        assertThat(requested.customerId()).isEqualTo(customerId);
        assertThat(requested.idempotencyKey()).isEqualTo(session.getId().toString());
    }

    @Test
    void triggerIdentityVerification_faceMismatch_transitionsToIdvFailed() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref");
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("FACE_MISMATCH"));

        var result = service.triggerIdentityVerification(session.getId());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.IDV_FAILED);
        assertThat(result.getFailureReason()).isEqualTo("FACE_MISMATCH");
    }

    @Test
    void triggerIdentityVerification_documentExpired_transitionsToIdvFailed() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref");
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("DOCUMENT_EXPIRED"));

        var result = service.triggerIdentityVerification(session.getId());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.IDV_FAILED);
        assertThat(result.getFailureReason()).isEqualTo("DOCUMENT_EXPIRED");
    }

    @Test
    void triggerIdentityVerification_livenessFailed_transitionsToIdvFailed() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref");
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("LIVENESS_FAILED"));

        var result = service.triggerIdentityVerification(session.getId());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.IDV_FAILED);
        assertThat(result.getFailureReason()).isEqualTo("LIVENESS_FAILED");
    }

    @Test
    void triggerIdentityVerification_lowQuality_revertsToDocsUploaded() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref");
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("LOW_QUALITY"));

        var result = service.triggerIdentityVerification(session.getId());

        // LOW_QUALITY is recoverable — session goes back to DOCS_UPLOADED so customer can re-upload
        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.DOCS_UPLOADED);
        assertThat(result.getFailureReason()).isEqualTo("LOW_QUALITY");
        verify(kafkaProducer, never()).publishAccountRequested(any());
    }

    @Test
    void triggerIdentityVerification_needsManualReview_transitionsToNeedsReview() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.DOCS_UPLOADED);
        session.setFirstName("John"); session.setLastName("Test");
        session.setDateOfBirth("1990-01-01"); session.setEmail("john@example.com");

        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentClient.uploadDocument(any(), any(), any(), any())).thenReturn("doc-ref");
        when(idvClient.verify(any(), any(), any(), any(), any()))
                .thenReturn(new IdvServiceClient.VerificationResult("NEEDS_MANUAL_REVIEW"));

        var result = service.triggerIdentityVerification(session.getId());

        assertThat(result.getStatus()).isEqualTo(OnboardingStatus.NEEDS_REVIEW);
    }

    @Test
    void handleAccountOpened_transitionsToComplete() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.ACCOUNT_CREATING);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.handleAccountOpened(session.getId(), "GB12345678901234567890");

        assertThat(session.getStatus()).isEqualTo(OnboardingStatus.COMPLETE);
        assertThat(session.getAccountNumber()).isEqualTo("GB12345678901234567890");

        // status.changed event must include accountNumber
        var captor = ArgumentCaptor.forClass(OnboardingStatusChangedEvent.class);
        verify(kafkaProducer, atLeastOnce()).publishStatusChanged(captor.capture());
        var completeEvent = captor.getAllValues().stream()
                .filter(e -> e.newState() == OnboardingStatus.COMPLETE)
                .findFirst().orElseThrow();
        assertThat(completeEvent.accountNumber()).isEqualTo("GB12345678901234567890");
    }

    @Test
    void handleAccountFailed_retryable_transitionsToAccountCreationPending() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.ACCOUNT_CREATING);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.handleAccountFailed(session.getId(), "CORE_BANKING_UNAVAILABLE", true);

        assertThat(session.getStatus()).isEqualTo(OnboardingStatus.ACCOUNT_CREATION_PENDING);
    }

    @Test
    void handleAccountFailed_notRetryable_transitionsToFailed() {
        var session = TestDataBuilder.aSession();
        session.transitionTo(OnboardingStatus.ACCOUNT_CREATING);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(sessionRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(historyRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.handleAccountFailed(session.getId(), "DUPLICATE_ACCOUNT", false);

        assertThat(session.getStatus()).isEqualTo(OnboardingStatus.FAILED);
    }

    @Test
    void getSession_throwsWhenNotFound() {
        var id = UUID.randomUUID();
        when(sessionRepo.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getSession(id))
                .isInstanceOf(SessionNotFoundException.class);
    }
}
