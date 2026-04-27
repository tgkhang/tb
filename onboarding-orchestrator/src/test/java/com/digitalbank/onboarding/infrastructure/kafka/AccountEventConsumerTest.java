package com.digitalbank.onboarding.infrastructure.kafka;

import com.digitalbank.onboarding.application.OnboardingSessionService;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountFailedEvent;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountOpenedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AccountEventConsumerTest {

    @Mock OnboardingSessionService sessionService;
    @InjectMocks AccountEventConsumer consumer;

    @Test
    void onAccountOpened_delegatesToService() {
        var sessionId = UUID.randomUUID();
        var event = new AccountOpenedEvent(
                UUID.randomUUID(), sessionId, UUID.randomUUID(), UUID.randomUUID(),
                "GB12345678901234567890", "20-00-00", Instant.now());

        consumer.onAccountOpened(event);

        verify(sessionService).handleAccountOpened(sessionId, "GB12345678901234567890");
    }

    @Test
    void onAccountFailed_retryable_delegatesToService() {
        var sessionId = UUID.randomUUID();
        var event = new AccountFailedEvent(
                UUID.randomUUID(), sessionId, UUID.randomUUID(), UUID.randomUUID(),
                "CORE_BANKING_UNAVAILABLE", true, Instant.now());

        consumer.onAccountFailed(event);

        verify(sessionService).handleAccountFailed(sessionId, "CORE_BANKING_UNAVAILABLE", true);
    }

    @Test
    void onAccountFailed_nonRetryable_delegatesToService() {
        var sessionId = UUID.randomUUID();
        var event = new AccountFailedEvent(
                UUID.randomUUID(), sessionId, UUID.randomUUID(), UUID.randomUUID(),
                "DUPLICATE_ACCOUNT", false, Instant.now());

        consumer.onAccountFailed(event);

        verify(sessionService).handleAccountFailed(sessionId, "DUPLICATE_ACCOUNT", false);
    }
}
