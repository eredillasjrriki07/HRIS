package com.rdev.hris.identity.api.security;

import com.rdev.hris.identity.application.permission.EffectivePermissionService;
import com.rdev.hris.identity.contracts.actor.ActorType;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import com.rdev.hris.identity.domain.role.PermissionCode;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Optional;
import java.util.UUID;

@Component
class SecurityContextCurrentActor implements CurrentActor {

    private final EffectivePermissionService permissions;

    SecurityContextCurrentActor(EffectivePermissionService permissions) {
        this.permissions = permissions;
    }

    @Override
    public ActorType type() {
        if (jwt().isPresent()) {
            return ActorType.USER;
        }
        return RequestContextHolder.getRequestAttributes() == null ? ActorType.SYSTEM : ActorType.ANONYMOUS;
    }

    @Override
    public Optional<UUID> userId() {
        return jwt().map(jwt -> UUID.fromString(jwt.getSubject()));
    }

    @Override
    public Optional<UUID> sessionId() {
        return jwt().map(jwt -> UUID.fromString(jwt.getClaimAsString("sid")));
    }

    @Override
    public boolean has(String permissionCode) {
        return userId().map(id -> permissions.forUser(id).contains(PermissionCode.of(permissionCode))).orElse(false);
    }

    private static Optional<Jwt> jwt() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token
                ? Optional.of(token.getToken()) : Optional.empty();
    }
}
