package com.mockboard.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Persists {@link RenderFailureKind} as lowercase API values (template, script). */
@Converter(autoApply = false)
public class RenderFailureKindConverter implements AttributeConverter<RenderFailureKind, String> {

    @Override
    public String convertToDatabaseColumn(RenderFailureKind attribute) {
        return attribute == null ? null : attribute.toApiValue();
    }

    @Override
    public RenderFailureKind convertToEntityAttribute(String dbData) {
        return RenderFailureKind.fromApiValue(dbData);
    }
}
