package com.digitalbank.onboarding.infrastructure.kafka;

import com.digitalbank.onboarding.application.OnboardingSessionService;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountFailedEvent;
import com.digitalbank.onboarding.infrastructure.kafka.events.AccountOpenedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AccountEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(AccountEventConsumer.class);

    private final OnboardingSessionService sessionService;

    public AccountEventConsumer(OnboardingSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @KafkaListener(topics = "account.opened", groupId = "onboarding-orchestrator")
    public void onAccountOpened(AccountOpenedEvent event) {
        try {
            MDC.put("correlationId", event.correlationId().toString());
            MDC.put("sessionId", event.sessionId().toString());
            log.info("Received account.opened accountNumber={}", event.accountNumber());
            sessionService.handleAccountOpened(event.sessionId(), event.accountNumber());

        } finally {
            MDC.clear();
        }
    }

    @KafkaListener(topics = "account.failed", groupId = "onboarding-orchestrator")
    public void onAccountFailed(AccountFailedEvent event) {
        try {
            MDC.put("correlationId", event.correlationId().toString());
            MDC.put("sessionId", event.sessionId().toString());
            log.warn("Received account.failed failureReason={} retryable={}", event.failureReason(), event.retryable());
            sessionService.handleAccountFailed(event.sessionId(), event.failureReason(), event.retryable());
        } finally {
            MDC.clear();
        }
    }
}
