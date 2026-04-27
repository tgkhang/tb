package com.digitalbank.onboarding.domain;

import java.io.Serializable;

public record DocumentRefs(
        String idFront,
        String idBack,
        String selfie
) implements Serializable {}
