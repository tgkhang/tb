package com.digitalbank.onboarding.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_state_history")
public class SessionStateHistory {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_state")
    private OnboardingStatus previousState;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_state", nullable = false)
    private OnboardingStatus newState;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(name = "reason")
    private String reason;

    protected SessionStateHistory() {}

    public static SessionStateHistory record(UUID sessionId, OnboardingStatus from, OnboardingStatus to, String reason) {
        var h = new SessionStateHistory();
        h.id = UUID.randomUUID();
        h.sessionId = sessionId;
        h.previousState = from;
        h.newState = to;
        h.changedAt = Instant.now();
        h.reason = reason;
        return h;
    }

    public UUID getId() { return id; }
    public UUID getSessionId() { return sessionId; }
    public OnboardingStatus getPreviousState() { return previousState; }
    public OnboardingStatus getNewState() { return newState; }
    public Instant getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}
