package com.digitalbank.account.infrastructure.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean
    public NewTopic accountOpenedTopic() {
        return TopicBuilder.name("account.opened").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic accountFailedTopic() {
        return TopicBuilder.name("account.failed").partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic accountRequestedDlqTopic() {
        return TopicBuilder.name("account.requested.dlq").partitions(1).replicas(1).build();
    }
}
