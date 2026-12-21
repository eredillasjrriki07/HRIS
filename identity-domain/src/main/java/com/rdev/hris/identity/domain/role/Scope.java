package com.rdev.hris.identity.domain.role;

import com.rdev.hris.identity.domain.exception.IdentityErrors;

import java.util.Objects;

public record Scope(ScopeType type, String value) {

    public static final Scope GLOBAL = new Scope(ScopeType.GLOBAL, null);

    public Scope {
        Objects.requireNonNull(type, "type");
        if (type == ScopeType.GLOBAL && value != null) {
            throw IdentityErrors.invalidScope();
        }
    }
}