package com.rdev.hris.identity.application.port;

/** Refresh tokens and one-time links. Only the hash may be stored. */
public interface SecretTokens {

    /** A new URL-safe random secret with at least 256 bits of entropy. */
    String generate();

    /** SHA-256. */
    String hash(String rawToken);
}
