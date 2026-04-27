package com.digitalbank.onboarding.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PersonalDetailsRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank String dateOfBirth,
        @NotBlank @Email String email,
        @NotBlank String phone
) {}
