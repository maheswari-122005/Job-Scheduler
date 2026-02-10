package com.example.jobscheduler.converter;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class InstantConverterTest {

    private final InstantConverter converter = new InstantConverter();

    @Test
    void testConvertToEntityAttribute_ISO8601() {
        String isoTime = "2023-10-05T10:15:30Z";
        Instant result = converter.convertToEntityAttribute(isoTime);
        assertNotNull(result);
        assertEquals(Instant.parse(isoTime), result);
    }

    @Test
    void testConvertToEntityAttribute_SQLiteFormat() {
        // This is the format SQLite often stores if not strictly controlled
        String sqliteTime = "2023-10-05 10:15:30";
        // This fails currently on systems where we strictly need the millis handling if
        // present or just robustness
        // But specifically for the bug at hand:
        Instant result = converter.convertToEntityAttribute(sqliteTime);
        assertNotNull(result);
    }

    @Test
    void testConvertToEntityAttribute_SQLiteFormatWithMillis() {
        // The failing format found in DB: yyyy-MM-dd HH:mm:ss.SSS
        String sqliteTimeWithMillis = "2026-02-04 19:27:39.031";
        Instant result = converter.convertToEntityAttribute(sqliteTimeWithMillis);
        assertNotNull(result);
    }

    @Test
    void testConvertToEntityAttribute_Null() {
        assertNull(converter.convertToEntityAttribute(null));
    }
}
