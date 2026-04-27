package com.digitalbank.onboarding.web.dto;

import com.digitalbank.onboarding.domain.OnboardingStatus;

import java.util.UUID;

public record SessionResultResponse(
        UUID sessionId,
        UUID correlationId,
        OnboardingStatus status,
        UUID customerId,
        String accountNumber,
        String failureReason
) {}
