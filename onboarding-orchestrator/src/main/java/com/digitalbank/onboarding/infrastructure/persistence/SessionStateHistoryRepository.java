package com.digitalbank.onboarding.infrastructure.persistence;

import com.digitalbank.onboarding.domain.SessionStateHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SessionStateHistoryRepository extends JpaRepository<SessionStateHistory, UUID> {}
