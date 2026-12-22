package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.Role;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(schema = "identity", name = "identity_role")
class RoleEntity {

    @Id
    UUID id;
    String name;
    String description;
    boolean systemRole;
    Instant createdAt;
    Instant updatedAt;
    @Version
    long version;
    @ElementCollection
    @CollectionTable(schema = "identity", name = "identity_role_permission", joinColumns = @JoinColumn(name = "role_id"))
    @Column(name = "permission_code")
    @BatchSize(size = 100)
    Set<String> permissionCodes = new HashSet<>();

    void copyFrom(Role role) {
        id = role.id();
        name = role.name();
        description = role.description();
        systemRole = role.isSystem();
        createdAt = role.createdAt();
        updatedAt = role.updatedAt();
        Set<String> wanted = role.permissionCodes().stream().map(PermissionCode::value).collect(Collectors.toSet());
        permissionCodes.retainAll(wanted);
        permissionCodes.addAll(wanted);
    }

    Role toDomain() {
        return Role.restore(id, name, description, systemRole,
                permissionCodes.stream().map(PermissionCode::of).collect(Collectors.toSet()),
                createdAt, updatedAt, version);
    }
}
