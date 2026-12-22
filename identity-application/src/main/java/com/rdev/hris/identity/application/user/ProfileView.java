package com.rdev.hris.identity.application.user;

import java.util.List;
import java.util.UUID;

/** Response of GET /me. */
public record ProfileView(UUID id, String email, String displayName, boolean mustChangePassword, List<String> roles,
                          List<String> permissions) {
}
