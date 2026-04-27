package com.digitalbank.account.application;

import com.digitalbank.account.domain.AccountRequest;
import com.digitalbank.account.infrastructure.http.CoreBankingClient;
import com.digitalbank.account.infrastructure.kafka.AccountEventProducer;
import com.digitalbank.account.infrastructure.kafka.events.AccountFailedEvent;
import com.digitalbank.account.infrastructure.kafka.events.AccountOpenedEvent;
import com.digitalbank.account.infrastructure.kafka.events.AccountRequestedEvent;
import com.digitalbank.account.infrastructure.persistence.AccountRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpServerErrorException;

import java.time.Instant;
import java.util.UUID;

@Service
public class AccountCreationService {

    private static final Logger log = LoggerFactory.getLogger(AccountCreationService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final AccountRequestRepository repository;
    private final CoreBankingClient coreBankingClient;
    private final AccountEventProducer producer;

    public AccountCreationService(AccountRequestRepository repository,
                                   CoreBankingClient coreBankingClient,
                                   AccountEventProducer producer) {
        this.repository = repository;
        this.coreBankingClient = coreBankingClient;
        this.producer = producer;
    }

    @Transactional
    public void processAccountRequest(AccountRequestedEvent event) {
        MDC.put("correlationId", event.correlationId().toString());
        MDC.put("sessionId", event.sessionId().toString());
        try {
            var existing = repository.findById(event.sessionId());
            if (existing.isPresent() && existing.get().getAccountNumber() != null) {
                log.info("Idempotent: account already created for sessionId={}", event.sessionId());
                return;
            }

            var request = existing.orElseGet(() ->
                    repository.save(AccountRequest.create(event.sessionId(), event.correlationId(), event.customerId())));

            request.incrementAttempt();
            log.info("Processing account request sessionId={} attempt={}", event.sessionId(), request.getAttemptCount());

            try {
                var response = coreBankingClient.createAccount(event.sessionId(), event.correlationId(), event.customerId());
                request.markOpened(response.accountNumber());
                repository.save(request);

                producer.publishOpened(new AccountOpenedEvent(
                        UUID.randomUUID(),
                        event.sessionId(),
                        event.correlationId(),
                        event.customerId(),
                        response.accountNumber(),
                        response.sortCode(),
                        Instant.now()));

            } catch (HttpServerErrorException e) {
                boolean retryable = request.getAttemptCount() < MAX_ATTEMPTS;
                request.markFailed(e.getMessage());
                repository.save(request);

                producer.publishFailed(new AccountFailedEvent(
                        UUID.randomUUID(),
                        event.sessionId(),
                        event.correlationId(),
                        event.customerId(),
                        e.getMessage(),
                        retryable,
                        Instant.now()));
            }
        } finally {
            MDC.clear();
        }
    }
}
