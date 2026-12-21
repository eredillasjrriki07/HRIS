package com.rdev.hris.identity.domain.session;

public enum RevocationReason {
    LOGOUT,
    LOGOUT_ALL,
    ADMIN_REVOKED,
    USER_DEACTIVATED,
    PASSWORD_CHANGED,
    PASSWORD_RESET,
    REFRESH_TOKEN_REUSE
}
