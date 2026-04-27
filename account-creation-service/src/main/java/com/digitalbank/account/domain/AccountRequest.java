package com.digitalbank.account.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_requests")
public class AccountRequest {

    @Id
    private UUID sessionId;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AccountRequestStatus status;

    @Column(name = "account_number")
    private String accountNumber;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AccountRequest() {}

    public static AccountRequest create(UUID sessionId, UUID correlationId, UUID customerId) {
        var r = new AccountRequest();
        r.sessionId = sessionId;
        r.correlationId = correlationId;
        r.customerId = customerId;
        r.status = AccountRequestStatus.PROCESSING;
        r.attemptCount = 0;
        r.createdAt = Instant.now();
        r.updatedAt = Instant.now();
        return r;
    }

    public void markOpened(String accountNumber) {
        this.accountNumber = accountNumber;
        this.status = AccountRequestStatus.OPENED;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String reason) {
        this.failureReason = reason;
        this.status = AccountRequestStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    public void incrementAttempt() {
        this.attemptCount++;
        this.updatedAt = Instant.now();
    }

    public UUID getSessionId() { return sessionId; }
    public UUID getCorrelationId() { return correlationId; }
    public UUID getCustomerId() { return customerId; }
    public AccountRequestStatus getStatus() { return status; }
    public String getAccountNumber() { return accountNumber; }
    public String getFailureReason() { return failureReason; }
    public int getAttemptCount() { return attemptCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
