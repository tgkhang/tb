package com.digitalbank.onboarding.infrastructure.kafka;

import com.digitalbank.onboarding.infrastructure.kafka.events.AccountRequestedEvent;
import com.digitalbank.onboarding.infrastructure.kafka.events.OnboardingStatusChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class OnboardingKafkaProducer {

    private static final Logger log = LoggerFactory.getLogger(OnboardingKafkaProducer.class);

    static final String TOPIC_ACCOUNT_REQUESTED = "account.requested";
    static final String TOPIC_STATUS_CHANGED = "onboarding.status.changed";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public OnboardingKafkaProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishAccountRequested(AccountRequestedEvent event) {
        log.info("Publishing account.requested sessionId={} correlationId={}", event.sessionId(), event.correlationId());
        kafkaTemplate.send(TOPIC_ACCOUNT_REQUESTED, event.sessionId().toString(), event);
    }

    public void publishStatusChanged(OnboardingStatusChangedEvent event) {
        log.info("Publishing onboarding.status.changed sessionId={} {} -> {}",
                event.sessionId(), event.previousStatus(), event.newStatus());
        kafkaTemplate.send(TOPIC_STATUS_CHANGED, event.sessionId().toString(), event);
    }
}
