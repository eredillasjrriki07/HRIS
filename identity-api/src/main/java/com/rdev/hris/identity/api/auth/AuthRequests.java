package com.rdev.hris.identity.api.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Passwords and tokens are hidden from toString(), because Spring can log request bodies. For the same reason their
 * only constraint is @NotBlank: validation errors contain the rejected value.
 */
final class AuthRequests {

    private AuthRequests() {
    }

    /** COOKIE is for browsers; BODY is for clients without a cookie store. */
    enum TokenTransport {
        COOKIE,
        BODY
    }

    record Login(@NotBlank String email, @NotBlank String password, TokenTransport tokenTransport) {
        Login {
            tokenTransport = tokenTransport == null ? TokenTransport.COOKIE : tokenTransport;
        }

        @Override
        public String toString() {
            return "Login[***]";
        }
    }

    record Refresh(String refreshToken) {
        @Override
        public String toString() {
            return "Refresh[***]";
        }
    }

    record AcceptInvitation(@NotBlank String token, @NotBlank String password) {
        @Override
        public String toString() {
            return "AcceptInvitation[***]";
        }
    }

    record ForgotPassword(@NotBlank String email) {
    }

    record ResetPassword(@NotBlank String token, @NotBlank String newPassword) {
        @Override
        public String toString() {
            return "ResetPassword[***]";
        }
    }

    record ChangePassword(@NotBlank String currentPassword, @NotBlank String newPassword) {
        @Override
        public String toString() {
            return "ChangePassword[***]";
        }
    }
}
