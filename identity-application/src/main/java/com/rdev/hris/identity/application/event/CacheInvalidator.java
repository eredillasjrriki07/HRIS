package com.rdev.hris.identity.application.event;

import com.rdev.hris.identity.application.port.AccessRevocationCache;
import com.rdev.hris.identity.application.port.EffectivePermissionCache;
import com.rdev.hris.identity.domain.event.IdentityEvents.*;
import com.rdev.hris.identity.domain.shared.DomainEvent;

/** Runs right after commit. */
public final class CacheInvalidator {

    private final EffectivePermissionCache permissions;
    private final AccessRevocationCache revocations;

    public CacheInvalidator(EffectivePermissionCache permissions, AccessRevocationCache revocations) {
        this.permissions = permissions;
        this.revocations = revocations;
    }

    public void handle(DomainEvent event) {
        switch (event) {
            case UserDeactivated e -> {
                revocations.userDeactivated(e.aggregateId());
                permissions.evict(e.aggregateId());
            }
            case UserReactivated e -> {
                revocations.userReactivated(e.aggregateId());
                permissions.evict(e.aggregateId());
            }
            case SessionRevoked e -> revocations.sessionRevoked(e.aggregateId());
            case UserActivated _, RoleAssigned _, RoleRevoked _ -> permissions.evict(event.aggregateId());
            // Any number of users may hold the role, and role edits are rare.
            case RolePermissionsChanged _, RoleDeleted _ -> permissions.evictAll();
            default -> {
            }
        }
    }
}
