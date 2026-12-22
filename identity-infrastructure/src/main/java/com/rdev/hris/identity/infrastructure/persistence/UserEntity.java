package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.role.RoleAssignment;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.domain.user.User;
import com.rdev.hris.identity.domain.user.UserStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.BatchSize;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(schema = "identity", name = "identity_user")
class UserEntity {

    @Id
    UUID id;
    String email;
    String displayName;
    String passwordHash;
    @Enumerated(EnumType.STRING)
    UserStatus status;
    boolean mustChangePassword;
    Instant lastLoginAt;
    int failedLoginAttempts;
    Instant lockedUntil;
    Instant createdAt;
    Instant updatedAt;
    @Version
    long version;
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 100)
    List<RoleAssignmentEntity> assignments = new ArrayList<>();

    void copyFrom(User user) {
        id = user.id();
        email = user.email().value();
        displayName = user.displayName();
        passwordHash = user.passwordHash();
        status = user.status();
        mustChangePassword = user.mustChangePassword();
        lastLoginAt = user.lastLoginAt();
        failedLoginAttempts = user.failedLoginAttempts();
        lockedUntil = user.lockedUntil();
        createdAt = user.createdAt();
        updatedAt = user.updatedAt();

        Set<UUID> wanted = user.roleAssignments().stream().map(RoleAssignment::id).collect(Collectors.toSet());
        assignments.removeIf(a -> !wanted.contains(a.id));
        Set<UUID> existing = assignments.stream().map(a -> a.id).collect(Collectors.toSet());
        user.roleAssignments().stream()
                .filter(a -> !existing.contains(a.id()))
                .forEach(a -> assignments.add(RoleAssignmentEntity.of(this, a)));
    }

    User toDomain() {
        return User.restore(id, Email.of(email), displayName, passwordHash, status, mustChangePassword, lastLoginAt,
                failedLoginAttempts, lockedUntil, assignments.stream().map(RoleAssignmentEntity::toDomain).toList(),
                createdAt, updatedAt, version);
    }
}
