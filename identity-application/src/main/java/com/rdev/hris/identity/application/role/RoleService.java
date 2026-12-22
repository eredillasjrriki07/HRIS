package com.rdev.hris.identity.application.role;

import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.GrantGuard;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.shared.Actors;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import com.rdev.hris.identity.domain.role.PermissionCode;
import com.rdev.hris.identity.domain.role.Role;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Endpoint permissions are enforced by the API layer; rules about the data itself are enforced here. */
public final class RoleService {

    private final RoleRepository roles;
    private final GrantGuard grantGuard;
    private final DomainEventPublisher events;
    private final CurrentActor actor;
    private final UnitOfWork unitOfWork;
    private final Clock clock;

    public RoleService(RoleRepository roles, GrantGuard grantGuard, DomainEventPublisher events, CurrentActor actor,
                       UnitOfWork unitOfWork, Clock clock) {
        this.roles = roles;
        this.grantGuard = grantGuard;
        this.events = events;
        this.actor = actor;
        this.unitOfWork = unitOfWork;
        this.clock = clock;
    }

    public List<RoleView> list() {
        Map<UUID, Long> userCounts = roles.countUsers();
        return roles.findAll().stream().map(role -> toView(role, userCounts)).toList();
    }

    public RoleView get(UUID roleId) {
        return toView(load(roleId), roles.countUsers());
    }

    public UUID create(String name, String description, Collection<String> permissionCodes) {
        UUID callerId = Actors.requireUserId(actor);
        Set<PermissionCode> permissions = parse(permissionCodes);
        return unitOfWork.execute(() -> {
            grantGuard.ensureCanAdd(callerId, permissions);
            Role role = Role.create(name, description, permissions, callerId, clock.instant());
            ensureNameIsFree(role);
            roles.save(role);
            events.publishFrom(role);
            return role.id();
        });
    }

    /** @param expectedVersion version the caller last read */
    public void update(UUID roleId, String name, String description, long expectedVersion) {
        UUID callerId = Actors.requireUserId(actor);
        unitOfWork.run(() -> {
            Role role = loadVersion(roleId, expectedVersion);
            role.updateDetails(name, description, callerId, clock.instant());
            ensureNameIsFree(role);
            roles.save(role);
            events.publishFrom(role);
        });
    }

    /** @param expectedVersion version the caller last read */
    public void replacePermissions(UUID roleId, Collection<String> permissionCodes, long expectedVersion) {
        UUID callerId = Actors.requireUserId(actor);
        Set<PermissionCode> permissions = parse(permissionCodes);
        unitOfWork.run(() -> {
            Role role = loadVersion(roleId, expectedVersion);
            grantGuard.ensureCanAdd(callerId, role.permissionsAddedBy(permissions));
            role.replacePermissions(permissions, callerId, clock.instant());
            roles.save(role);
            events.publishFrom(role);
        });
    }

    public void delete(UUID roleId) {
        UUID callerId = Actors.requireUserId(actor);
        unitOfWork.run(() -> {
            Role role = load(roleId);
            role.markDeleted(roles.isAssigned(roleId), callerId, clock.instant());
            roles.delete(role);
            events.publishFrom(role);
        });
    }

    private Role load(UUID roleId) {
        return roles.findById(roleId).orElseThrow(IdentityErrors::roleNotFound);
    }

    private Role loadVersion(UUID roleId, long expectedVersion) {
        Role role = load(roleId);
        if (role.version() != expectedVersion) {
            throw ApplicationErrors.concurrencyConflict();
        }
        return role;
    }

    private void ensureNameIsFree(Role role) {
        if (roles.findByName(role.name()).filter(other -> !other.id().equals(role.id())).isPresent()) {
            throw IdentityErrors.roleNameTaken();
        }
    }

    private static Set<PermissionCode> parse(Collection<String> codes) {
        return codes.stream().map(PermissionCode::of).collect(Collectors.toSet());
    }

    private static RoleView toView(Role role, Map<UUID, Long> userCounts) {
        return new RoleView(role.id(), role.name(), role.description(), role.isSystem(),
                role.permissionCodes().stream().map(PermissionCode::value).sorted().toList(),
                userCounts.getOrDefault(role.id(), 0L), role.createdAt(), role.updatedAt(), role.version());
    }
}
