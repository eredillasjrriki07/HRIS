package com.rdev.hris.identity.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.rdev.hris.identity.application.port.EffectivePermissionCache;
import com.rdev.hris.identity.domain.role.PermissionCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** For a single application instance; see {@link InMemoryAccessRevocationCache}. */
@Component
class InMemoryEffectivePermissionCache implements EffectivePermissionCache {

    private record Key(UUID userId, long generation) {
    }

    private final Cache<Key, Set<PermissionCode>> cache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(5))
            .maximumSize(10_000)
            .build();
    /** Moving to a new generation also drops values that are still being loaded, which invalidateAll() does not promise. */
    private final AtomicLong generation = new AtomicLong();

    @Override
    public Set<PermissionCode> get(UUID userId, Supplier<Set<PermissionCode>> loader) {
        return cache.get(new Key(userId, generation.get()), _ -> loader.get());
    }

    @Override
    public void evict(UUID userId) {
        cache.invalidate(new Key(userId, generation.get())); // waits for a load in progress, then removes its result
    }

    @Override
    public void evictAll() {
        generation.incrementAndGet();
    }
}
