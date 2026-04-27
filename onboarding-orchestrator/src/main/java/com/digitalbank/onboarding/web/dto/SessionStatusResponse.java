package com.digitalbank.onboarding.web.dto;

import com.digitalbank.onboarding.domain.OnboardingStatus;

import java.time.Instant;
import java.util.UUID;

public record SessionStatusResponse(
        UUID sessionId,
        UUID correlationId,
        OnboardingStatus status,
        String failureReason,
        Instant updatedAt
) {}
