package com.rdev.hris.identity.application.port;

public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);

    /** Does the same amount of work as {@link #matches}, for accounts that have no password to check. */
    void verifyDummy(String rawPassword);
}
