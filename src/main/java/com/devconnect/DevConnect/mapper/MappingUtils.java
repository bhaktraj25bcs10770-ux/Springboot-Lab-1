package com.devconnect.DevConnect.mapper;

import java.util.Locale;

/** Small string helpers shared by the mappers. */
final class MappingUtils {

    private MappingUtils() {}

    static String trim(String value) {
        return value == null ? null : value.trim();
    }

    /** Optional fields: an empty/blank string means "no value". */
    static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Used by PATCH for required columns: a supplied value may not be blank. */
    static String requireNotBlank(String value, String fieldName) {
        if (value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}
