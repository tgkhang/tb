package com.digitalbank.onboarding.infrastructure.kafka.events;

import java.time.Instant;
import java.util.UUID;

public record AccountRequestedEvent(
        UUID eventId,
        UUID sessionId,
        UUID correlationId,
        UUID customerId,
        String customerRef,
        String idempotencyKey,
        Instant requestedAt
) {}
