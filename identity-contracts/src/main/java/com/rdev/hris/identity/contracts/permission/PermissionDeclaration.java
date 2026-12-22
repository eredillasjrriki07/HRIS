package com.rdev.hris.identity.contracts.permission;

import java.util.Objects;
import java.util.Set;

/**
 * A permission declared by module code.
 *
 * @param code       lowercase module.resource.action
 * @param scopeType  optional; reserved, unused in the MVP
 * @param delegable  reserved, unused in the MVP
 * @param fieldGroup optional; reserved, unused in the MVP
 * @param requires   codes this permission builds on, e.g. edit requires view
 */
public record PermissionDeclaration(String code, String description, String scopeType, boolean delegable,
                                    String fieldGroup, Set<String> requires) {

    public PermissionDeclaration {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(description, "description");
        requires = Set.copyOf(requires);
    }

    public static PermissionDeclaration of(String code, String description, String... requires) {
        return new PermissionDeclaration(code, description, null, false, null, Set.of(requires));
    }
}
