package com.rdev.hris.identity.domain.role;

import com.rdev.hris.identity.domain.exception.IdentityErrors;

import java.util.regex.Pattern;

/** Lowercase module.resource.action, e.g. identity.users.view or identity.role-assignments.manage. */
public record PermissionCode(String value) implements Comparable<PermissionCode> {

    private static final Pattern FORMAT =
            Pattern.compile("^[a-z][a-z0-9-]*\\.[a-z][a-z0-9-]*\\.[a-z][a-z0-9-]*$");

    public PermissionCode {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw IdentityErrors.invalidPermissionCode();
        }
    }

    public static PermissionCode of(String value) {
        return new PermissionCode(value);
    }

    @Override
    public int compareTo(PermissionCode other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
