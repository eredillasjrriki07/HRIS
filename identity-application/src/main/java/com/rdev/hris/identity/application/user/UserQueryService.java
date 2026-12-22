package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.permission.EffectivePermissionService;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.Role;
import com.rdev.hris.identity.domain.role.RoleAssignment;
import com.rdev.hris.identity.domain.user.User;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public final class UserQueryService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final EffectivePermissionService permissions;
    private final CurrentActor actor;
    private final Clock clock;

    public UserQueryService(UserRepository users, RoleRepository roles, EffectivePermissionService permissions,
                            CurrentActor actor, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.permissions = permissions;
        this.actor = actor;
        this.clock = clock;
    }

    public Page<UserSummaryView> search(UserSearch search) {
        Instant now = clock.instant();
        return users.search(search).map(user -> new UserSummaryView(user.id(), user.email().value(),
                user.displayName(), user.status(), user.isLockedOut(now), user.lastLoginAt()));
    }

    public UserDetailView get(UUID userId) {
        User user = load(userId);
        Instant lockedUntil = user.isLockedOut(clock.instant()) ? user.lockedUntil() : null;
        return new UserDetailView(user.id(), user.email().value(), user.displayName(), user.status(), lockedUntil,
                user.mustChangePassword(), user.lastLoginAt(), user.createdAt(), user.updatedAt(), user.version(),
                assignmentsOf(user));
    }

    public ProfileView me() {
        User user = load(Actors.requireUserId(actor));
        return new ProfileView(user.id(), user.email().value(), user.displayName(), user.mustChangePassword(),
                assignmentsOf(user).stream().map(RoleAssignmentView::roleName).sorted().toList(),
                permissions.forUser(user.id()).stream().map(PermissionCode::value).sorted().toList());
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(IdentityErrors::userNotFound);
    }

    private List<RoleAssignmentView> assignmentsOf(User user) {
        List<UUID> roleIds = user.roleAssignments().stream().map(RoleAssignment::roleId).toList();
        Map<UUID, String> names = roles.findAllById(roleIds).stream().collect(Collectors.toMap(Role::id, Role::name));
        return user.roleAssignments().stream()
                .map(a -> new RoleAssignmentView(a.id(), a.roleId(), names.get(a.roleId())))
                .toList();
    }
}
