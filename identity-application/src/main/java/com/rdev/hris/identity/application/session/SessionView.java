package com.rdev.hris.identity.application.session;

import java.time.Instant;
import java.util.UUID;

public record SessionView(UUID id, String ipAddress, String userAgent, Instant createdAt, Instant expiresAt,
                          boolean current) {
}
