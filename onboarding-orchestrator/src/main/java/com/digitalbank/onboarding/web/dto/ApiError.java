package com.digitalbank.onboarding.web.dto;

import java.util.List;
import java.util.UUID;

public record ApiError(
        int status,
        String code,
        String message,
        List<FieldError> fieldErrors,
        UUID correlationId
) {
    public record FieldError(String field, String message) {}

    public static ApiError of(int status, String code, String message, UUID correlationId) {
        return new ApiError(status, code, message, List.of(), correlationId);
    }
}
