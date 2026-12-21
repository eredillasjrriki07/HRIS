package com.rdev.hris.identity.domain.role;

import com.rdev.hris.identity.domain.event.IdentityEvents;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.shared.AggregateRoot;
import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Instant;
import java.util.*;

/** Administrator-managed set of permission codes. actorId == null means a system actor. */
public final class Role extends AggregateRoot {

    private static final int NAME_MAX = 100;
    private static final int DESCRIPTION_MAX = 500;

    private final UUID id;
    private String name;
    private String description;
    private final boolean system;
    private final Set<PermissionCode> permissionCodes = new HashSet<>();
    private final Instant createdAt;
    private Instant updatedAt;
    private boolean deleted;

    private Role(UUID id, String name, String description, boolean system,
                 Set<PermissionCode> permissionCodes, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.system = system;
        this.permissionCodes.addAll(permissionCodes);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // ------------------------------------------------------------------ factories

    public static Role create(String name, String description, Set<PermissionCode> permissions, UUID actorId, Instant now) {
        Role role = new Role(UuidV7.next(), validateName(name), validateDescription(description), false, permissions, now, now);
        role.raise(new IdentityEvents.RoleCreated(UuidV7.next(), now, role.id, actorId, role.name));
        return role;
    }

    /** Used by the idempotent seeder for Super Admin, User Admin and Auditor. */
    public static Role createSystem(String name, String description, Set<PermissionCode> permissions, Instant now) {
        Role role = new Role(UuidV7.next(), validateName(name), validateDescription(description), true, permissions, now, now);
        role.raise(new IdentityEvents.RoleCreated(UuidV7.next(), now, role.id, null, role.name));
        return role;
    }

    public static Role restore(UUID id, String name, String description, boolean system, Set<PermissionCode> permissions, Instant createdAt, Instant updatedAt, long version) {
        Role role = new Role(id, name, description, system, permissions, createdAt, updatedAt);
        role.restoreVersion(version);
        return role;
    }

    // ------------------------------------------------------------------ behavior

    public boolean isSuperAdmin() {
        return system && SystemRoles.SUPER_ADMIN.equals(name);
    }

    /** System roles cannot be renamed; their description may be edited. */
    public void updateDetails(String newName, String newDescription, UUID actorId, Instant now) {
        String validName = validateName(newName);
        String validDescription = validateDescription(newDescription);
        if (system && !validName.equals(name)) {
            throw IdentityErrors.systemRoleCannotBeRenamed();
        }
        if (validName.equals(name) && Objects.equals(validDescription, description)) {
            return;
        }
        String oldName = name;
        String oldDescription = description;
        this.name = validName;
        this.description = validDescription;
        touch(now);
        raise(new IdentityEvents.RoleUpdated(UuidV7.next(), now, id, actorId, oldName, validName, oldDescription, validDescription));
    }

    /** Permissions that {@code newPermissions} would add; used for the no-escalation check. */
    public Set<PermissionCode> permissionsAddedBy(Set<PermissionCode> newPermissions) {
        Set<PermissionCode> added = new TreeSet<>(newPermissions);
        added.removeAll(permissionCodes);
        return added;
    }

    /** Replaces the permission set. Super Admin is locked: it always holds the full catalog. */
    public void replacePermissions(Set<PermissionCode> newPermissions, UUID actorId, Instant now) {
        if (isSuperAdmin()) {
            throw IdentityErrors.superAdminPermissionsLocked();
        }
        applyPermissions(newPermissions, actorId, now);
    }

    /** Startup synchronization: Super Admin gets the complete current catalog. */
    public void syncFullCatalog(Set<PermissionCode> catalog, Instant now) {
        if (!isSuperAdmin()) {
            throw IdentityErrors.onlySuperAdminCarriesFullCatalog();
        }
        applyPermissions(catalog, null, now);
    }

    /** @param inUse true if any user is assigned this role (computed by the application layer) */
    public void markDeleted(boolean inUse, UUID actorId, Instant now) {
        if (system) {
            throw IdentityErrors.systemRoleCannotBeDeleted();
        }
        if (inUse) {
            throw IdentityErrors.roleInUse();
        }
        this.deleted = true;
        touch(now);
        raise(new IdentityEvents.RoleDeleted(UuidV7.next(), now, id, actorId, name));
    }

    // ------------------------------------------------------------------ accessors

    public UUID id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public boolean isSystem() { return system; }
    public boolean isDeleted() { return deleted; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }

    public Set<PermissionCode> permissionCodes() {
        return Collections.unmodifiableSet(permissionCodes);
    }

    // ------------------------------------------------------------------ helpers

    private void applyPermissions(Set<PermissionCode> newPermissions, UUID actorId, Instant now) {
        Set<PermissionCode> added = new TreeSet<>(newPermissions);
        added.removeAll(permissionCodes);
        Set<PermissionCode> removed = new TreeSet<>(permissionCodes);
        removed.removeAll(newPermissions);
        if (added.isEmpty() && removed.isEmpty()) {
            return;
        }
        permissionCodes.clear();
        permissionCodes.addAll(newPermissions);
        touch(now);
        raise(new IdentityEvents.RolePermissionsChanged(UuidV7.next(), now, id, actorId,
                toStrings(added), toStrings(removed)));
    }

    private static Set<String> toStrings(Set<PermissionCode> codes) {
        Set<String> out = new TreeSet<>();
        codes.forEach(c -> out.add(c.value()));
        return out;
    }

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    private static String validateName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw IdentityErrors.required("Role name");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > NAME_MAX) {
            throw IdentityErrors.tooLong("Role name", NAME_MAX);
        }
        return trimmed;
    }

    private static String validateDescription(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > DESCRIPTION_MAX) {
            throw IdentityErrors.tooLong("Description", DESCRIPTION_MAX);
        }
        return trimmed;
    }
}