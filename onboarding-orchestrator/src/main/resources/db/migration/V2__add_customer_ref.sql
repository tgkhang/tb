ALTER TABLE onboarding_sessions
    ADD COLUMN IF NOT EXISTS customer_ref VARCHAR(50);
