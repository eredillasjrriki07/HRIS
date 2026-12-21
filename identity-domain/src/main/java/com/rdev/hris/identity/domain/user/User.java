package com.rdev.hris.identity.domain.user;

import com.rdev.hris.identity.domain.event.IdentityEvents;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.role.RoleAssignment;
import com.rdev.hris.identity.domain.role.Scope;
import com.rdev.hris.identity.domain.shared.AggregateRoot;
import com.rdev.hris.identity.domain.shared.UuidV7;

import java.time.Instant;
import java.util.*;

/**
 * Login principal. NOT an employee record: no job title, department, compensation, etc.
 * actorId == null means a system actor.
 */
public final class User extends AggregateRoot {

    private static final int DISPLAY_NAME_MAX = 150;

    private final UUID id;
    private final Email email;               // immutable in the MVP
    private String displayName;
    private String passwordHash;             // null until the invitation is accepted
    private UserStatus status;
    private boolean mustChangePassword;
    private Instant lastLoginAt;
    private int failedLoginAttempts;
    private Instant lockedUntil;             // lockout is NOT a lifecycle status
    private final List<RoleAssignment> roleAssignments = new ArrayList<>();
    private final Instant createdAt;
    private Instant updatedAt;

    private User(UUID id, Email email, String displayName, String passwordHash, UserStatus status, boolean mustChangePassword, Instant lastLoginAt, int failedLoginAttempts, Instant lockedUntil, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.status = status;
        this.mustChangePassword = mustChangePassword;
        this.lastLoginAt = lastLoginAt;
        this.failedLoginAttempts = failedLoginAttempts;
        this.lockedUntil = lockedUntil;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // ------------------------------------------------------------------ factories

    /**
     * Admin invites a user: created in INVITED status without a password.
     */
    public static User invite(Email email, String displayName, UUID invitedBy, Instant now) {
        Objects.requireNonNull(email, "email");
        User user = new User(UuidV7.next(), email, validateDisplayName(displayName), null, UserStatus.INVITED, false, null, 0, null, now, now);
        user.raise(new IdentityEvents.UserInvited(UuidV7.next(), now, user.id, invitedBy));
        return user;
    }

    /**
     * Initial Super Admin created from deployment configuration when no users exist.
     */
    public static User bootstrapSuperAdmin(Email email, String displayName, String passwordHash, Instant now) {
        Objects.requireNonNull(email, "email");
        requireHash(passwordHash);
        User user = new User(UuidV7.next(), email, validateDisplayName(displayName), passwordHash, UserStatus.ACTIVE, true /* MustChangePassword */, null, 0, null, now, now);
        user.raise(new IdentityEvents.UserActivated(UuidV7.next(), now, user.id, UserStatus.ACTIVE.name()));
        return user;
    }

    /**
     * Rebuilds the aggregate from persistence. Raises no events.
     */
    public static User restore(UUID id, Email email, String displayName, String passwordHash, UserStatus status, boolean mustChangePassword, Instant lastLoginAt, int failedLoginAttempts, Instant lockedUntil, List<RoleAssignment> assignments, Instant createdAt, Instant updatedAt, long version) {
        User user = new User(id, email, displayName, passwordHash, status, mustChangePassword, lastLoginAt, failedLoginAttempts, lockedUntil, createdAt, updatedAt);
        user.roleAssignments.addAll(assignments);
        user.restoreVersion(version);
        return user;
    }

    // ------------------------------------------------------------------ invitation

    /**
     * Invitation accepted: INVITED -> ACTIVE. The hash must already satisfy the password policy.
     */
    public void activateFromInvitation(String newPasswordHash, Instant now) {
        if (status != UserStatus.INVITED) {
            throw IdentityErrors.onlyInvitedCanAcceptInvitation();
        }
        requireHash(newPasswordHash);
        this.passwordHash = newPasswordHash;
        this.status = UserStatus.ACTIVE;
        this.mustChangePassword = false;
        touch(now);
        raise(new IdentityEvents.UserActivated(UuidV7.next(), now, id, status.name()));
    }

    /**
     * The application layer invalidates the previous token and issues a new one.
     */
    public void resendInvitation(UUID actorId, Instant now) {
        if (status != UserStatus.INVITED) {
            throw IdentityErrors.onlyInvitedCanResendInvitation();
        }
        touch(now);
        raise(new IdentityEvents.InvitationResent(UuidV7.next(), now, id, actorId));
    }

    // ------------------------------------------------------------------ authentication

    public boolean isLockedOut(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /**
     * Only ACTIVE and not currently locked out.
     */
    public boolean canSignIn(Instant now) {
        return status == UserStatus.ACTIVE && passwordHash != null && !isLockedOut(now);
    }

    /**
     * Records a failed sign-in against a known user. Returns true if this attempt triggered a lockout.
     * Attempts during an active lockout do not extend it.
     */
    public boolean recordFailedLogin(Instant now, LockoutPolicy policy) {
        raise(new IdentityEvents.LoginFailed(UuidV7.next(), now, id));

        if (status != UserStatus.ACTIVE || isLockedOut(now)) {
            return false;
        }
        if (lockedUntil != null) { // previous lockout has expired: start a fresh count
            lockedUntil = null;
            failedLoginAttempts = 0;
        }

        failedLoginAttempts++;
        boolean locked = false;
        if (failedLoginAttempts >= policy.maxFailedAttempts()) {
            lockedUntil = now.plus(policy.lockDuration());
            failedLoginAttempts = 0;
            locked = true;
            raise(new IdentityEvents.AccountLocked(UuidV7.next(), now, id, lockedUntil));
        }
        touch(now);
        return locked;
    }

    public void recordSuccessfulLogin(UUID sessionId, Instant now) {
        if (!canSignIn(now)) {
            throw IdentityErrors.notEligibleToSignIn();
        }
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        this.lastLoginAt = now;
        touch(now);
        raise(new IdentityEvents.LoginSucceeded(UuidV7.next(), now, id, sessionId));
    }

    // ------------------------------------------------------------------ passwords

    /**
     * Returns true if a reset was started. Always call the same public response regardless of the result
     * (non-enumeration). Only ACTIVE accounts are eligible.
     */
    public boolean requestPasswordReset(Instant now) {
        if (status != UserStatus.ACTIVE) {
            return false;
        }
        raise(new IdentityEvents.PasswordResetRequested(UuidV7.next(), now, id));
        return true;
    }

    /**
     * Used for change-password and reset-password. Clears the forced-change flag and any lockout.
     * The application layer revokes sessions (all, or all others on change-password).
     */
    public void changePassword(String newPasswordHash, boolean viaReset, Instant now) {
        if (status != UserStatus.ACTIVE) {
            throw IdentityErrors.onlyActiveCanChangePassword();
        }
        requireHash(newPasswordHash);
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        touch(now);
        raise(new IdentityEvents.PasswordChanged(UuidV7.next(), now, id, viaReset));
    }

    // ------------------------------------------------------------------ administration

    public void updateDisplayName(String newDisplayName, UUID actorId, Instant now) {
        String validated = validateDisplayName(newDisplayName);
        if (validated.equals(displayName)) {
            return;
        }
        String old = displayName;
        this.displayName = validated;
        touch(now);
        raise(new IdentityEvents.UserProfileUpdated(UuidV7.next(), now, id, actorId, old, validated));
    }

    /**
     * @param isLastActiveSuperAdmin true when this user is the only remaining active Super Admin
     *                               (computed by the application layer)
     */
    public void deactivate(UUID actorId, boolean isLastActiveSuperAdmin, Instant now) {
        if (id.equals(actorId)) {
            throw IdentityErrors.cannotDeactivateSelf();
        }
        if (status != UserStatus.ACTIVE) {
            throw IdentityErrors.onlyActiveCanBeDeactivated();
        }
        if (isLastActiveSuperAdmin) {
            throw IdentityErrors.lastSuperAdmin();
        }
        this.status = UserStatus.DEACTIVATED;
        touch(now);
        raise(new IdentityEvents.UserDeactivated(UuidV7.next(), now, id, actorId, status.name()));
        // Application layer: revoke all sessions immediately.
    }

    public void reactivate(UUID actorId, Instant now) {
        if (status != UserStatus.DEACTIVATED) {
            throw IdentityErrors.onlyDeactivatedCanBeReactivated();
        }
        this.status = UserStatus.ACTIVE;
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        touch(now);
        raise(new IdentityEvents.UserReactivated(UuidV7.next(), now, id, actorId));
    }

    public void unlock(UUID actorId, Instant now) {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
        touch(now);
        raise(new IdentityEvents.UserUnlocked(UuidV7.next(), now, id, actorId));
    }

    // ------------------------------------------------------------------ role assignments (Global only in MVP)

    /**
     * Privilege-escalation checks are done beforehand via PrivilegeEscalationPolicy.
     */
    public RoleAssignment assignRole(UUID roleId, UUID actorId, Instant now) {
        Objects.requireNonNull(roleId, "roleId");
        boolean duplicate = roleAssignments.stream().anyMatch(a -> a.matches(roleId, Scope.GLOBAL));
        if (duplicate) {
            throw IdentityErrors.duplicateAssignment();
        }
        RoleAssignment assignment = new RoleAssignment(UuidV7.next(), id, roleId, Scope.GLOBAL);
        roleAssignments.add(assignment);
        touch(now);
        raise(new IdentityEvents.RoleAssigned(UuidV7.next(), now, id, actorId, assignment.id(), roleId));
        return assignment;
    }

    /**
     * @param wouldRemoveLastActiveSuperAdmin true when removing this assignment would leave no active
     *                                        Super Admin (computed by the application layer)
     */
    public void removeRoleAssignment(UUID assignmentId, UUID actorId,
                                     boolean wouldRemoveLastActiveSuperAdmin, Instant now) {
        RoleAssignment assignment = roleAssignments.stream()
                .filter(a -> a.id().equals(assignmentId))
                .findFirst()
                .orElseThrow(IdentityErrors::assignmentNotFound);
        if (wouldRemoveLastActiveSuperAdmin) {
            throw IdentityErrors.lastSuperAdmin();
        }
        roleAssignments.remove(assignment);
        touch(now);
        raise(new IdentityEvents.RoleRevoked(UuidV7.next(), now, id, actorId, assignment.id(), assignment.roleId()));
    }

    public boolean hasRole(UUID roleId) {
        return roleAssignments.stream().anyMatch(a -> a.roleId().equals(roleId));
    }

    // ------------------------------------------------------------------ accessors

    public UUID id() {
        return id;
    }

    public Email email() {
        return email;
    }

    public String displayName() {
        return displayName;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public UserStatus status() {
        return status;
    }

    public boolean mustChangePassword() {
        return mustChangePassword;
    }

    public Instant lastLoginAt() {
        return lastLoginAt;
    }

    public int failedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant lockedUntil() {
        return lockedUntil;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public List<RoleAssignment> roleAssignments() {
        return Collections.unmodifiableList(roleAssignments);
    }

    // ------------------------------------------------------------------ helpers

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    private static String validateDisplayName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw IdentityErrors.required("Display name");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > DISPLAY_NAME_MAX) {
            throw IdentityErrors.tooLong("Display name", DISPLAY_NAME_MAX);
        }
        return trimmed;
    }

    private static void requireHash(String hash) {
        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException("passwordHash is required");
        }
    }
}