package com.digitalbank.onboarding.infrastructure.persistence;

import com.digitalbank.onboarding.domain.DocumentRefs;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DocumentRefsConverter implements AttributeConverter<DocumentRefs, String> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public String convertToDatabaseColumn(DocumentRefs refs) {
        if (refs == null) return null;
        try {
            return MAPPER.writeValueAsString(refs);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot serialize DocumentRefs", e);
        }
    }

    @Override
    public DocumentRefs convertToEntityAttribute(String json) {
        if (json == null) return null;
        try {
            return MAPPER.readValue(json, DocumentRefs.class);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot deserialize DocumentRefs", e);
        }
    }
}
