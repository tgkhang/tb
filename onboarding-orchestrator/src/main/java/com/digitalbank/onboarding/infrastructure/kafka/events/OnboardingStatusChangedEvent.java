package com.digitalbank.onboarding.infrastructure.kafka.events;

import com.digitalbank.onboarding.domain.OnboardingStatus;

import java.time.Instant;
import java.util.UUID;

public record OnboardingStatusChangedEvent(
        UUID eventId,
        UUID sessionId,
        UUID correlationId,
        UUID customerId,
        OnboardingStatus previousState,
        OnboardingStatus newState,
        String accountNumber,
        Instant changedAt
) {}
