package com.rdev.hris.identity.application.role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * @param userCount users that hold the role, whatever their status
 * @param version concurrency token to send back when updating
 */
public record RoleView(UUID id, String name, String description, boolean system, List<String> permissions, long userCount,
                       Instant createdAt, Instant updatedAt, long version) {
}
