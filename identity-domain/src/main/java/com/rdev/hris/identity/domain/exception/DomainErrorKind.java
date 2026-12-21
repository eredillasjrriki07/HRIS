package com.rdev.hris.identity.domain.exception;

/** Category of a domain error; the API layer maps it to an HTTP status. */
public enum DomainErrorKind {
    VALIDATION,     // 400
    UNAUTHORIZED,   // 401
    FORBIDDEN,      // 403
    NOT_FOUND,      // 404
    CONFLICT        // 409
}