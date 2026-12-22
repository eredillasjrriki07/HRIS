package com.rdev.hris.identity.api.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

final class UserRequests {

    private UserRequests() {
    }

    record Invite(@NotBlank String email, @NotBlank String displayName, Set<@NotNull UUID> roleIds) {
        Invite {
            roleIds = roleIds == null ? Set.of() : roleIds;
        }
    }

    record Update(@NotBlank String displayName) {
    }

    record AssignRole(@NotNull UUID roleId) {
    }
}
