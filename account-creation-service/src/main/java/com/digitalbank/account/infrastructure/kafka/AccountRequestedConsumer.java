package com.digitalbank.account.infrastructure.kafka;

import com.digitalbank.account.application.AccountCreationService;
import com.digitalbank.account.infrastructure.kafka.events.AccountRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Component
public class AccountRequestedConsumer {

    private static final Logger log = LoggerFactory.getLogger(AccountRequestedConsumer.class);

    private final AccountCreationService accountCreationService;

    public AccountRequestedConsumer(AccountCreationService accountCreationService) {
        this.accountCreationService = accountCreationService;
    }

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 1000, multiplier = 2),
            dltTopicSuffix = ".dlq",
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltStrategy = org.springframework.kafka.retrytopic.DltStrategy.FAIL_ON_ERROR
    )
    @KafkaListener(topics = "account.requested", groupId = "account-creation-service")
    public void onAccountRequested(AccountRequestedEvent event) {
        log.info("Received account.requested sessionId={}", event.sessionId());
        accountCreationService.processAccountRequest(event);
    }
}
