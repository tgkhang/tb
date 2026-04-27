package com.digitalbank.onboarding.infrastructure.kafka.events;

import java.time.Instant;
import java.util.UUID;

public record AccountOpenedEvent(
        UUID eventId,
        UUID sessionId,
        UUID correlationId,
        UUID customerId,
        String accountNumber,
        String sortCode,
        Instant openedAt
) {}
