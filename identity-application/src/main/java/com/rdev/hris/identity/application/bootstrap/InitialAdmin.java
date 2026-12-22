package com.rdev.hris.identity.application.bootstrap;

/** Comes from protected deployment configuration, never from source code. */
public record InitialAdmin(String email, String displayName, String password) {

    @Override
    public String toString() {
        return "InitialAdmin[email=" + email + ", password=***]";
    }
}
