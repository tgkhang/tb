package com.digitalbank.onboarding.domain;

import com.digitalbank.onboarding.infrastructure.persistence.DocumentRefsConverter;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "onboarding_sessions")
public class OnboardingSession {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "idempotency_key", unique = true)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OnboardingStatus status;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "customer_ref")
    private String customerRef;

    @Column(name = "account_number")
    private String accountNumber;

    // Personal details (stored flat for simplicity)
    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "date_of_birth")
    private String dateOfBirth;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "document_refs", columnDefinition = "jsonb")
    @Convert(converter = DocumentRefsConverter.class)
    private DocumentRefs documentRefs;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    protected OnboardingSession() {}

    public static OnboardingSession create(UUID id, UUID correlationId, String idempotencyKey) {
        var session = new OnboardingSession();
        session.id = id;
        session.correlationId = correlationId;
        session.idempotencyKey = idempotencyKey;
        session.status = OnboardingStatus.INITIATED;
        session.createdAt = Instant.now();
        session.updatedAt = Instant.now();
        return session;
    }

    public void transitionTo(OnboardingStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCorrelationId() { return correlationId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public OnboardingStatus getStatus() { return status; }
    public UUID getCustomerId() { return customerId; }
    public String getAccountNumber() { return accountNumber; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getDateOfBirth() { return dateOfBirth; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public DocumentRefs getDocumentRefs() { return documentRefs; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }

    public String getCustomerRef() { return customerRef; }

    public void setCustomerId(UUID customerId) { this.customerId = customerId; this.updatedAt = Instant.now(); }
    public void setCustomerRef(String customerRef) { this.customerRef = customerRef; this.updatedAt = Instant.now(); }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; this.updatedAt = Instant.now(); }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setDocumentRefs(DocumentRefs documentRefs) { this.documentRefs = documentRefs; this.updatedAt = Instant.now(); }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
