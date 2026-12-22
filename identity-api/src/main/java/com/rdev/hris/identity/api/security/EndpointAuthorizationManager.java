package com.rdev.hris.identity.api.security;

import com.rdev.hris.identity.contracts.access.PublicEndpoint;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import com.rdev.hris.identity.contracts.access.SignedInEndpoint;
import com.rdev.hris.identity.contracts.actor.CurrentActor;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.lang.annotation.Annotation;
import java.util.function.Supplier;

/** Denies by default: access is only granted by an annotation on the endpoint. */
@Component
public class EndpointAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    /** @param requiredPermission for the audit log only; null if no permission was involved */
    public record Decision(boolean isGranted, boolean passwordChangeRequired, String requiredPermission)
            implements AuthorizationResult {
    }

    private static final Decision GRANTED = new Decision(true, false, null);
    private static final Decision DENIED = new Decision(false, false, null);
    private static final Decision PASSWORD_CHANGE_REQUIRED = new Decision(false, true, null);

    private final EndpointAccess endpointAccess;
    private final CurrentActor actor;

    EndpointAuthorizationManager(EndpointAccess endpointAccess, CurrentActor actor) {
        this.endpointAccess = endpointAccess;
        this.actor = actor;
    }

    @Override
    public Decision authorize(Supplier<? extends Authentication> authentication, RequestAuthorizationContext context) {
        Annotation access = endpointAccess.of(context.getRequest()).orElse(null);
        if (access instanceof PublicEndpoint) {
            return GRANTED;
        }
        if (!(authentication.get() instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            return DENIED; // becomes a 401
        }
        if (access == null) {
            return GRANTED; // there is no endpoint to protect; Spring MVC answers 404 or 405
        }
        boolean mustChangePassword = Boolean.TRUE.equals(token.getToken().getClaim("pwd_change_required"));
        if (mustChangePassword && !(access instanceof SignedInEndpoint s && s.allowedDuringPasswordChange())) {
            return PASSWORD_CHANGE_REQUIRED;
        }
        if (access instanceof RequiresPermission required) {
            return new Decision(actor.has(required.value()), false, required.value());
        }
        return GRANTED;
    }
}
