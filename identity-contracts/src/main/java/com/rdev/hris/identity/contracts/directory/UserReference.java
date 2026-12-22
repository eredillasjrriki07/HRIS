package com.rdev.hris.identity.contracts.directory;

import java.util.UUID;

public record UserReference(UUID userId, String displayName, AccountStatus status) {
}
