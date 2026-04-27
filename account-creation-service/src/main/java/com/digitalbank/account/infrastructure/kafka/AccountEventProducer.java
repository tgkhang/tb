package com.digitalbank.account.infrastructure.kafka;

import com.digitalbank.account.infrastructure.kafka.events.AccountFailedEvent;
import com.digitalbank.account.infrastructure.kafka.events.AccountOpenedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class AccountEventProducer {

    private static final Logger log = LoggerFactory.getLogger(AccountEventProducer.class);

    static final String TOPIC_ACCOUNT_OPENED = "account.opened";
    static final String TOPIC_ACCOUNT_FAILED = "account.failed";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AccountEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishOpened(AccountOpenedEvent event) {
        log.info("Publishing account.opened sessionId={} accountNumber={}", event.sessionId(), event.accountNumber());
        kafkaTemplate.send(TOPIC_ACCOUNT_OPENED, event.sessionId().toString(), event);
    }

    public void publishFailed(AccountFailedEvent event) {
        log.warn("Publishing account.failed sessionId={} reason={} retryable={}", event.sessionId(), event.reason(), event.retryable());
        kafkaTemplate.send(TOPIC_ACCOUNT_FAILED, event.sessionId().toString(), event);
    }
}
