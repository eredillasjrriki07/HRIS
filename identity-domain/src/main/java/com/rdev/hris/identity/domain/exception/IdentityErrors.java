package com.rdev.hris.identity.domain.exception;

import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Domain error catalogue. Codes are prefixed "identity." (authentication failures use "auth."). */
public final class IdentityErrors {

    private IdentityErrors() {}

    private static DomainException v(String code, String msg) {
        return new DomainException("identity." + code, msg, DomainErrorKind.VALIDATION);
    }

    private static DomainException c(String code, String msg) {
        return new DomainException("identity." + code, msg, DomainErrorKind.CONFLICT);
    }

    private static DomainException n(String code, String msg) {
        return new DomainException("identity." + code, msg, DomainErrorKind.NOT_FOUND);
    }

    private static DomainException f(String code, String msg, Map<String, Object> details) {
        return new DomainException("identity." + code, msg, DomainErrorKind.FORBIDDEN, details);
    }

    private static DomainException auth(String code, String msg, DomainErrorKind kind) {
        return new DomainException("auth." + code, msg, kind);
    }

    // ---- generic validation
    public static DomainException required(String field) {
        return v("required", field + " is required.");
    }

    public static DomainException tooLong(String field, int max) {
        return v("too_long", field + " must be at most " + max + " characters.");
    }

    public static DomainException invalidEmail() {
        return v("invalid_email", "Email format is invalid.");
    }

    public static DomainException invalidPermissionCode() {
        return v("invalid_permission_code", "Permission code must match module.resource.action (lowercase).");
    }

    public static DomainException invalidScope() {
        return v("invalid_scope", "A global scope has no scope value.");
    }

    // ---- password policy
    public static DomainException passwordRequired() {
        return v("password_required", "Password is required.");
    }

    public static DomainException passwordTooShort(int min) {
        return v("password_too_short", "Password must be at least " + min + " characters.");
    }

    public static DomainException passwordTooLong(int max) {
        return v("password_too_long", "Password must be at most " + max + " characters.");
    }

    public static DomainException passwordSameAsEmail() {
        return v("password_same_as_email", "Password must not be your email address.");
    }

    public static DomainException passwordTooCommon() {
        return v("password_too_common", "Password is too common.");
    }

    // ---- user lifecycle
    public static DomainException onlyInvitedCanAcceptInvitation() {
        return c("not_invited", "Only an invited user can accept an invitation.");
    }

    public static DomainException onlyInvitedCanResendInvitation() {
        return c("not_invited", "Invitation can only be resent to an invited user.");
    }

    public static DomainException onlyActiveCanChangePassword() {
        return c("user_not_active", "Only an active user can change the password.");
    }

    public static DomainException onlyActiveCanBeDeactivated() {
        return c("user_not_active", "Only an active user can be deactivated.");
    }

    public static DomainException onlyDeactivatedCanBeReactivated() {
        return c("user_not_deactivated", "Only a deactivated user can be reactivated.");
    }

    public static DomainException notEligibleToSignIn() {
        return c("not_eligible_to_sign_in", "User is not eligible to sign in.");
    }

    public static DomainException cannotDeactivateSelf() {
        return c("cannot_deactivate_self", "A user cannot deactivate their own account.");
    }

    public static DomainException lastSuperAdmin() {
        return c("last_super_admin", "The last active Super Admin cannot be removed or deactivated.");
    }

    public static DomainException emailTaken() {
        return c("email_taken", "A user with this email already exists.");
    }

    public static DomainException userNotFound() {
        return n("user_not_found", "User not found.");
    }

    // ---- roles and assignments
    public static DomainException systemRoleCannotBeRenamed() {
        return c("system_role_protected", "System roles cannot be renamed.");
    }

    public static DomainException systemRoleCannotBeDeleted() {
        return c("system_role_protected", "System roles cannot be deleted.");
    }

    public static DomainException superAdminPermissionsLocked() {
        return c("system_role_protected", "Super Admin permissions are managed by catalog synchronization.");
    }

    public static DomainException onlySuperAdminCarriesFullCatalog() {
        return c("system_role_protected", "Only Super Admin carries the full catalog.");
    }

    public static DomainException roleInUse() {
        return c("role_in_use", "The role is assigned to at least one user and cannot be deleted.");
    }

    public static DomainException roleNameTaken() {
        return c("role_name_taken", "A role with this name already exists.");
    }

    public static DomainException roleNotFound() {
        return n("role_not_found", "Role not found.");
    }

    public static DomainException duplicateAssignment() {
        return c("duplicate_assignment", "The user already has this role assignment.");
    }

    public static DomainException assignmentNotFound() {
        return n("assignment_not_found", "Role assignment not found.");
    }

    public static DomainException privilegeEscalation(Set<PermissionCode> missing) {
        // Message is generic on purpose; the missing codes are for the protected audit event only.
        Set<String> codes = new TreeSet<>();
        missing.forEach(p -> codes.add(p.value()));
        return f("privilege_escalation", "Caller does not hold the permissions being granted.",
                Map.of("missingPermissions", codes));
    }

    // ---- sessions and tokens
    public static DomainException sessionNotFound() {
        return n("session_not_found", "Session not found.");
    }

    public static DomainException invalidCredentials() {
        return auth("invalid_credentials", "Invalid credentials.", DomainErrorKind.UNAUTHORIZED);
    }

    public static DomainException invalidRefreshToken() {
        return auth("invalid_refresh_token", "Refresh token is invalid, expired or revoked.",
                DomainErrorKind.UNAUTHORIZED);
    }

    public static DomainException invalidOneTimeToken() {
        return auth("invalid_token", "The link is invalid, expired or already used.",
                DomainErrorKind.VALIDATION);
    }
}