package com.rdev.hris.identity.domain.event;

import com.rdev.hris.identity.domain.shared.DomainEvent;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class IdentityEvents {

    private IdentityEvents() {
    }

    // ---------- Users (aggregateId = userId) ----------
    public record UserInvited(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId) implements DomainEvent {
    }

    public record InvitationResent(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId) implements DomainEvent {
    }

    public record UserActivated(UUID eventId, Instant occurredAt, UUID aggregateId, String status) implements DomainEvent {
    }

    public record UserProfileUpdated(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, String oldDisplayName, String newDisplayName) implements DomainEvent {
    }

    public record UserDeactivated(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, String status) implements DomainEvent {
    }

    public record UserReactivated(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId) implements DomainEvent {
    }

    public record UserUnlocked(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId) implements DomainEvent {
    }

    // ---------- Roles (aggregateId = roleId, except RoleAssigned/RoleRevoked = userId) ----------
    public record RoleCreated(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, String name) implements DomainEvent {
    }

    public record RoleUpdated(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, String oldName, String newName, String oldDescription, String newDescription) implements DomainEvent {
    }

    public record RoleDeleted(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, String name) implements DomainEvent {
    }

    public record RolePermissionsChanged(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, Set<String> added, Set<String> removed) implements DomainEvent {
    }

    public record RoleAssigned(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, UUID assignmentId, UUID roleId) implements DomainEvent {
    }

    public record RoleRevoked(UUID eventId, Instant occurredAt, UUID aggregateId, UUID actorId, UUID assignmentId, UUID roleId) implements DomainEvent {
    }

    // ---------- Credentials (aggregateId = userId) ----------
    public record PasswordChanged(UUID eventId, Instant occurredAt, UUID aggregateId, boolean viaReset) implements DomainEvent {
    }

    public record PasswordResetRequested(UUID eventId, Instant occurredAt, UUID aggregateId) implements DomainEvent {
    }

    // ---------- Sign-in and sessions ----------
    public record LoginSucceeded(UUID eventId, Instant occurredAt, UUID aggregateId, UUID sessionId) implements DomainEvent {
    }

    /**
     * aggregateId = userId. Failures for unknown emails are recorded by the application layer without a user.
     */
    public record LoginFailed(UUID eventId, Instant occurredAt, UUID aggregateId) implements DomainEvent {
    }

    public record AccountLocked(UUID eventId, Instant occurredAt, UUID aggregateId, Instant lockedUntil) implements DomainEvent {
    }

    /**
     * aggregateId = sessionId.
     */
    public record SessionRevoked(UUID eventId, Instant occurredAt, UUID aggregateId, UUID userId, String reason) implements DomainEvent {
    }

    /**
     * aggregateId = sessionId.
     */
    public record RefreshTokenReuseDetected(UUID eventId, Instant occurredAt, UUID aggregateId, UUID userId) implements DomainEvent {
    }
}
