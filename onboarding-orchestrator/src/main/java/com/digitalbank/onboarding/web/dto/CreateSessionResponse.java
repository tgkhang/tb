package com.digitalbank.onboarding.web.dto;

import java.util.UUID;

public record CreateSessionResponse(
        UUID sessionId,
        UUID correlationId
) {}
