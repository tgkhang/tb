package com.digitalbank.onboarding.web.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateSessionRequest(
        @NotBlank String productType
) {}
