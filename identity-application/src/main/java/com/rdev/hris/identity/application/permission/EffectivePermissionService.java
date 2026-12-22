package com.rdev.hris.identity.application.permission;

import com.rdev.hris.identity.application.port.EffectivePermissionCache;
import com.rdev.hris.identity.application.port.PermissionCatalogRepository;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.domain.role.EffectivePermissions;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.RoleAssignment;
import com.rdev.hris.identity.domain.user.UserStatus;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class EffectivePermissionService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PermissionCatalogRepository catalog;
    private final EffectivePermissionCache cache;

    public EffectivePermissionService(UserRepository users, RoleRepository roles,
                                      PermissionCatalogRepository catalog, EffectivePermissionCache cache) {
        this.users = users;
        this.roles = roles;
        this.catalog = catalog;
        this.cache = cache;
    }

    /** Cached; for endpoint checks. */
    public Set<PermissionCode> forUser(UUID userId) {
        return cache.get(userId, () -> resolve(userId));
    }

    /** Straight from the database; for decisions about granting permissions. */
    public Set<PermissionCode> resolve(UUID userId) {
        return users.findById(userId)
                .filter(user -> user.status() == UserStatus.ACTIVE)
                .map(user -> user.roleAssignments().stream().map(RoleAssignment::roleId).collect(Collectors.toSet()))
                .map(roleIds -> Set.copyOf(EffectivePermissions.resolve(roles.findAllById(roleIds), catalog.activeCodes())))
                .orElse(Set.of());
    }
}
