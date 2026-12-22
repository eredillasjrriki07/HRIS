package com.rdev.hris.identity.api.web;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.rdev.hris.identity.api.config.IdentityWebProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * Sliding-window limits, counted in memory: like the caches in identity-infrastructure this is for a SINGLE
 * application instance and needs a shared store (or an API gateway) before scaling out.
 */
@Component
public class RateLimiter {

    private record Key(String operation, String caller) {
    }

    private final Cache<Key, Deque<Instant>> requests = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofHours(1)) // the longest window
            .maximumSize(100_000)
            .build();
    private final IdentityWebProperties.RateLimits limits;
    private final Clock clock;

    RateLimiter(IdentityWebProperties properties, Clock clock) {
        this.limits = properties.rateLimits();
        this.clock = clock;
    }

    public void login(String ipAddress) {
        acquire(new Key("login", ipAddress), limits.loginPerMinute(), Duration.ofMinutes(1));
    }

    public void refresh(String ipAddress) {
        acquire(new Key("refresh", ipAddress), limits.refreshPerMinute(), Duration.ofMinutes(1));
    }

    /** Counts unknown addresses too, so that the limit does not reveal which accounts exist. */
    public void forgotPassword(String email) {
        acquire(new Key("forgot-password", email.trim().toLowerCase(Locale.ROOT)), limits.forgotPasswordPerHour(),
                Duration.ofHours(1));
    }

    private void acquire(Key key, int limit, Duration window) {
        Instant now = clock.instant();
        requests.asMap().compute(key, (_, existing) -> {
            Deque<Instant> recent = existing == null ? new ArrayDeque<>() : existing;
            while (!recent.isEmpty() && !recent.peekFirst().plus(window).isAfter(now)) {
                recent.removeFirst();
            }
            if (recent.size() >= limit) {
                throw new RateLimitExceededException(Duration.between(now, recent.peekFirst().plus(window)));
            }
            recent.addLast(now);
            return recent;
        });
    }
}
