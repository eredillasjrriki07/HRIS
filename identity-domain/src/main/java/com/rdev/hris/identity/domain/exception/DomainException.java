package com.rdev.hris.identity.domain.exception;

import java.util.Map;

public class DomainException extends RuntimeException {

    private final String code;
    private final DomainErrorKind kind;
    private final Map<String, Object> details;

    public DomainException(String code, String message, DomainErrorKind kind) {
        this(code, message, kind, Map.of());
    }

    public DomainException(String code, String message, DomainErrorKind kind, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.kind = kind;
        this.details = Map.copyOf(details);
    }

    /** Stable application code, e.g. "identity.last_super_admin". */
    public String code() {
        return code;
    }

    public DomainErrorKind kind() {
        return kind;
    }

    /** Extra data for the protected audit event only (never secrets, never returned to the caller). */
    public Map<String, Object> details() {
        return details;
    }
}