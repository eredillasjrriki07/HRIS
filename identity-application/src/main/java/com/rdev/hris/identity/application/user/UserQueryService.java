package com.rdev.hris.identity.application.user;

import com.rdev.hris.identity.application.permission.EffectivePermissionService;
import com.rdev.hris.identity.application.port.OneTimeTokenRepository;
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
import com.rdev.hris.identity.domain.user.UserStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class UserQueryService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final OneTimeTokenRepository tokens;
    private final EffectivePermissionService permissions;
    private final CurrentActor actor;
    private final Clock clock;

    public UserQueryService(UserRepository users, RoleRepository roles, OneTimeTokenRepository tokens,
                            EffectivePermissionService permissions, CurrentActor actor, Clock clock) {
        this.users = users;
        this.roles = roles;
        this.tokens = tokens;
        this.permissions = permissions;
        this.actor = actor;
        this.clock = clock;
    }

    public Page<UserSummaryView> search(UserSearch search) {
        Instant now = clock.instant();
        Page<User> found = users.search(search, now);
        Map<UUID, Instant> invitations = invitationExpiries(found.items());
        Map<UUID, String> roleNames = roleNames(found.items());
        return found.map(user -> new UserSummaryView(user.id(), user.email().value(), user.displayName(), user.status(),
                user.isLockedOut(now), user.isLockedOut(now) ? user.lockedUntil() : null, invitations.get(user.id()),
                user.roleAssignments().stream().map(a -> roleNames.get(a.roleId())).distinct().sorted().toList(),
                user.lastLoginAt()));
    }

    public UserStatusCounts countByStatus() {
        Map<UserStatus, Long> counts = users.countByStatus();
        return new UserStatusCounts(counts.values().stream().mapToLong(Long::longValue).sum(),
                counts.getOrDefault(UserStatus.ACTIVE, 0L), counts.getOrDefault(UserStatus.INVITED, 0L),
                counts.getOrDefault(UserStatus.DEACTIVATED, 0L));
    }

    public UserDetailView get(UUID userId) {
        User user = load(userId);
        Instant lockedUntil = user.isLockedOut(clock.instant()) ? user.lockedUntil() : null;
        return new UserDetailView(user.id(), user.email().value(), user.displayName(), user.status(), lockedUntil,
                invitationExpiries(List.of(user)).get(user.id()), user.mustChangePassword(), user.lastLoginAt(), user.createdAt(), user.updatedAt(), user.version(),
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
        Map<UUID, String> names = roleNames(List.of(user));
        return user.roleAssignments().stream()
                .map(a -> new RoleAssignmentView(a.id(), a.roleId(), names.get(a.roleId())))
                .toList();
    }

    private Map<UUID, String> roleNames(List<User> users) {
        Set<UUID> roleIds = users.stream().flatMap(user -> user.roleAssignments().stream()).map(RoleAssignment::roleId)
                .collect(Collectors.toSet());
        return roles.findAllById(roleIds).stream().collect(Collectors.toMap(Role::id, Role::name));
    }

    private Map<UUID, Instant> invitationExpiries(List<User> users) {
        List<UUID> invited = users.stream().filter(user -> user.status() == UserStatus.INVITED).map(User::id).toList();
        return invited.isEmpty() ? Map.of() : tokens.findInvitationExpiries(invited);
    }
}
