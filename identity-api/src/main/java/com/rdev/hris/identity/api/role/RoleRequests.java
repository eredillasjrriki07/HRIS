package com.rdev.hris.identity.api.role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

final class RoleRequests {

    private RoleRequests() {
    }

    record Create(@NotBlank String name, String description, Set<@NotNull String> permissions) {
        Create {
            permissions = permissions == null ? Set.of() : permissions;
        }
    }

    record Update(@NotBlank String name, String description) {
    }

    /** The complete new set; anything missing from it is removed from the role. */
    record ReplacePermissions(@NotNull Set<@NotNull String> permissions) {
    }
}
