package com.example.jobscheduler.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.Instant;

@Converter(autoApply = true)
public class InstantConverter implements AttributeConverter<Instant, String> {

    @Override
    public String convertToDatabaseColumn(Instant attribute) {
        if (attribute == null) {
            return null;
        }
        return attribute.toString();
    }

    @Override
    public Instant convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        try {
            return Instant.parse(dbData);
        } catch (java.time.format.DateTimeParseException e) {
            try {
                // Fallback for SQLite Default (yyyy-MM-dd HH:mm:ss) - Assumes UTC
                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter
                        .ofPattern("yyyy-MM-dd HH:mm:ss")
                        .withZone(java.time.ZoneId.of("UTC"));
                return Instant.from(formatter.parse(dbData));
            } catch (Exception ex) {
                try {
                    // Fallback for SQLite with millis (yyyy-MM-dd HH:mm:ss.SSS) - Assumes UTC
                    java.time.format.DateTimeFormatter formatterMillis = java.time.format.DateTimeFormatter
                            .ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
                            .withZone(java.time.ZoneId.of("UTC"));
                    return Instant.from(formatterMillis.parse(dbData));
                } catch (Exception ex2) {
                    throw new IllegalArgumentException("Could not parse timestamp: " + dbData, e);
                }
            }
        }
    }
}
