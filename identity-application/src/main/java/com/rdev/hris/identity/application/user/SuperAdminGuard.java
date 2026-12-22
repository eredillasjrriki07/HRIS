package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.role.SystemRoles;
import com.rdev.hris.identity.domain.user.User;
import com.rdev.hris.identity.domain.user.UserStatus;

/** Must be called inside a transaction. */
public final class SuperAdminGuard {

    private final RoleRepository roles;
    private final UserRepository users;

    public SuperAdminGuard(RoleRepository roles, UserRepository users) {
        this.roles = roles;
        this.users = users;
    }

    /**
     * Locks the Super Admin role first, so that two administrators removing each other at the same moment are handled
     * one after the other and cannot both succeed.
     */
    public boolean isLastActive(User user) {
        Role superAdmin = lockSuperAdminRole();
        return user.status() == UserStatus.ACTIVE
                && user.hasRole(superAdmin.id())
                && users.countActiveWithRole(superAdmin.id()) <= 1;
    }

    private Role lockSuperAdminRole() {
        return roles.findByNameForUpdate(SystemRoles.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Super Admin role has not been seeded"));
    }
}
