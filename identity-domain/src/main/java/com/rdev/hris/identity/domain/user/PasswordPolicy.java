package com.rdev.hris.identity.domain.user;

import com.rdev.hris.identity.domain.exception.IdentityErrors;

import java.util.Locale;

/**
 * 12-128 characters, no composition rules, reject common passwords and the user's own email.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private final CommonPasswords commonPasswords;

    public PasswordPolicy(CommonPasswords commonPasswords) {
        this.commonPasswords = commonPasswords;
    }

    public void validate(String password, Email email) {
        if (password == null) {
            throw IdentityErrors.passwordRequired();
        }
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            throw IdentityErrors.passwordTooShort(MIN_LENGTH);
        }
        if (length > MAX_LENGTH) {
            throw IdentityErrors.passwordTooLong(MAX_LENGTH);
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (email != null && lower.equals(email.value())) {
            throw IdentityErrors.passwordSameAsEmail();
        }
        if (commonPasswords.contains(lower)) {
            throw IdentityErrors.passwordTooCommon();
        }
    }
}
