package com.digitalbank.onboarding.web;

import com.digitalbank.onboarding.application.OnboardingSessionService;
import com.digitalbank.onboarding.application.SessionNotFoundException;
import com.digitalbank.onboarding.web.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/onboarding/sessions")
public class OnboardingController {

    private final OnboardingSessionService sessionService;

    public OnboardingController(OnboardingSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping
    public ResponseEntity<CreateSessionResponse> createSession(
            @Valid @RequestBody CreateSessionRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        var session = sessionService.createSession(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CreateSessionResponse(session.getId(), session.getCorrelationId()));
    }

    @PutMapping("/{sessionId}/details")
    public ResponseEntity<SessionStatusResponse> submitDetails(
            @PathVariable UUID sessionId,
            @Valid @RequestBody PersonalDetailsRequest request) {
        var session = sessionService.submitDetails(sessionId, request);
        return ResponseEntity.ok(toStatusResponse(session));
    }

    @PostMapping("/{sessionId}/identity")
    public ResponseEntity<SessionStatusResponse> triggerIdentity(@PathVariable UUID sessionId) {
        var session = sessionService.triggerIdentityVerification(sessionId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(toStatusResponse(session));
    }

    @GetMapping("/{sessionId}/status")
    public ResponseEntity<SessionStatusResponse> getStatus(@PathVariable UUID sessionId) {
        var session = sessionService.getSession(sessionId);
        return ResponseEntity.ok(toStatusResponse(session));
    }

    @GetMapping("/{sessionId}/result")
    public ResponseEntity<SessionResultResponse> getResult(@PathVariable UUID sessionId) {
        var session = sessionService.getSession(sessionId);
        return ResponseEntity.ok(new SessionResultResponse(
                session.getId(), session.getCorrelationId(), session.getStatus(),
                session.getCustomerId(), session.getAccountNumber(), session.getFailureReason()));
    }

    private SessionStatusResponse toStatusResponse(com.digitalbank.onboarding.domain.OnboardingSession s) {
        return new SessionStatusResponse(s.getId(), s.getCorrelationId(), s.getStatus(),
                s.getFailureReason(), s.getUpdatedAt());
    }
}
