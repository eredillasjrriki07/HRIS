package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.domain.role.PermissionCode;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Entries expire after five minutes as a safety net; events evict them sooner. */
public interface EffectivePermissionCache {

    /** The adapter must not keep a value whose loading overlapped with an eviction. */
    Set<PermissionCode> get(UUID userId, Supplier<Set<PermissionCode>> loader);

    void evict(UUID userId);

    void evictAll();
}
