package com.digitalbank.onboarding;

import com.digitalbank.onboarding.domain.OnboardingSession;
import com.digitalbank.onboarding.web.dto.CreateSessionRequest;
import com.digitalbank.onboarding.web.dto.PersonalDetailsRequest;

import java.util.UUID;

public final class TestDataBuilder {

    private TestDataBuilder() {}

    public static OnboardingSession aSession() {
        return OnboardingSession.create(UUID.randomUUID(), UUID.randomUUID(), "idem-" + UUID.randomUUID());
    }

    public static OnboardingSession aSessionWithId(UUID id) {
        return OnboardingSession.create(id, UUID.randomUUID(), "idem-" + id);
    }

    public static PersonalDetailsRequest personalDetails() {
        return new PersonalDetailsRequest(
                "John", "Test", "1990-01-01",
                "john.test@example.com", "+44700000000");
    }

    public static CreateSessionRequest createSessionRequest() {
        return new CreateSessionRequest("CURRENT_ACCOUNT");
    }
}
