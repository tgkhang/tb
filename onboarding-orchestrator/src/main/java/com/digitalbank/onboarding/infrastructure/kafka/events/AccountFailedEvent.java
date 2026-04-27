package com.digitalbank.onboarding.infrastructure.kafka.events;

import java.time.Instant;
import java.util.UUID;

public record AccountFailedEvent(
        UUID eventId,
        UUID sessionId,
        UUID correlationId,
        UUID customerId,
        String failureReason,
        boolean retryable,
        Instant failedAt
) {}
