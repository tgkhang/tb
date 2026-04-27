package com.digitalbank.onboarding.infrastructure.persistence;

import com.digitalbank.onboarding.domain.OnboardingSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OnboardingSessionRepository extends JpaRepository<OnboardingSession, UUID> {
    Optional<OnboardingSession> findByIdempotencyKey(String idempotencyKey);
}
