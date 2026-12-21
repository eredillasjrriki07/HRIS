package com.rdev.hris.identity.domain.user;

import com.rdev.hris.identity.domain.exception.IdentityErrors;

import java.util.Locale;
import java.util.regex.Pattern;

/** Normalized (trimmed, lower-cased) e-mail address. Case-insensitive uniqueness relies on this normalization. */
public record Email(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_LENGTH = 254;

    public Email {
        if (value == null || value.isBlank()) {
            throw IdentityErrors.required("Email");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_LENGTH || !FORMAT.matcher(normalized).matches()) {
            throw IdentityErrors.invalidEmail();
        }
        value = normalized;
    }

    public static Email of(String raw) {
        return new Email(raw);
    }

    @Override
    public String toString() {
        return value;
    }
}