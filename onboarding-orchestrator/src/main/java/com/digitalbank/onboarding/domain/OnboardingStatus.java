package com.digitalbank.onboarding.domain;

public enum OnboardingStatus {
    INITIATED,
    DETAILS_PENDING,
    DOCS_UPLOADED,
    IDENTITY_CHECKING,
    COMPLIANCE_PENDING,
    ACCOUNT_CREATING,
    ACCOUNT_CREATION_PENDING,
    COMPLETE,
    IDV_FAILED,
    NEEDS_REVIEW,
    FAILED
}
