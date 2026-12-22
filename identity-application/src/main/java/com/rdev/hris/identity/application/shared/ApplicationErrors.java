package com.rdev.hris.identity.application.shared;

import com.rdev.hris.identity.domain.exception.DomainErrorKind;
import com.rdev.hris.identity.domain.exception.DomainException;

import java.util.Collection;
import java.util.Map;
import java.util.TreeSet;

/** Errors that only exist at the use-case level. Domain rules use IdentityErrors. */
public final class ApplicationErrors {

    private ApplicationErrors() {
    }

    public static DomainException unauthenticated() {
        return new DomainException("auth.unauthenticated", "Authentication is required.", DomainErrorKind.UNAUTHORIZED);
    }

    public static DomainException concurrencyConflict() {
        return new DomainException("identity.concurrency_conflict",
                "The record was changed by someone else. Reload it and try again.", DomainErrorKind.CONFLICT);
    }

    public static DomainException currentPasswordIncorrect() {
        return new DomainException("identity.current_password_incorrect", "Current password is incorrect.",
                DomainErrorKind.VALIDATION);
    }

    public static DomainException passwordUnchanged() {
        return new DomainException("identity.password_unchanged",
                "The new password must be different from the current password.", DomainErrorKind.VALIDATION);
    }

    public static DomainException unknownPermissions(Collection<String> codes) {
        return new DomainException("identity.unknown_permission",
                "One or more permission codes are not in the permission catalog.", DomainErrorKind.VALIDATION,
                Map.of("unknownPermissions", new TreeSet<>(codes)));
    }

    public static DomainException invalidPage(int maxPage, int maxSize) {
        return new DomainException("identity.invalid_page",
                "Page must be between 0 and " + maxPage + " and size between 1 and " + maxSize + ".", DomainErrorKind.VALIDATION);
    }
}
