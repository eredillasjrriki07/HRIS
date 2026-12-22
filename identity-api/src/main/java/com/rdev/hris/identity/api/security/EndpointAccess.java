package com.rdev.hris.identity.api.security;

import com.rdev.hris.identity.contracts.access.PublicEndpoint;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import com.rdev.hris.identity.contracts.access.SignedInEndpoint;
import com.rdev.hris.identity.contracts.permission.PermissionDeclaration;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Reads the access annotation of the controller method that Spring MVC would call for a request. */
@Component
public class EndpointAccess implements SmartInitializingSingleton {

    private final RequestMappingHandlerMapping handlers;
    private final List<PermissionDeclarationProvider> permissionProviders;

    EndpointAccess(@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlers,
                   List<PermissionDeclarationProvider> permissionProviders) {
        this.handlers = handlers;
        this.permissionProviders = permissionProviders;
    }

    /** Empty if no endpoint matches the request. */
    Optional<Annotation> of(HttpServletRequest request) {
        try {
            if (!ServletRequestPathUtils.hasParsedRequestPath(request)) {
                ServletRequestPathUtils.parseAndCache(request);
            }
            HandlerExecutionChain chain = handlers.getHandler(request);
            return chain != null && chain.getHandler() instanceof HandlerMethod method
                    ? Optional.of(declaredOn(method)) : Optional.empty();
        } catch (Exception e) {
            return Optional.empty(); // e.g. unsupported method; Spring MVC reports it once the caller is authenticated
        }
    }

    public boolean isPublic(HttpServletRequest request) {
        return of(request).filter(PublicEndpoint.class::isInstance).isPresent();
    }

    /**
     * Stops the application if any endpoint has no access annotation or names an undeclared permission.
     * Endpoints of libraries are left out: they cannot carry the annotations, and the security filters deny them by default.
     */
    @Override
    public void afterSingletonsInstantiated() {
        Set<String> declared = permissionProviders.stream().flatMap(p -> p.permissions().stream())
                .map(PermissionDeclaration::code).collect(Collectors.toSet());
        handlers.getHandlerMethods().values().stream()
                .filter(method -> !isFromLibrary(method.getBeanType().getName()))
                .forEach(method -> verify(method, declared));
    }

    private static boolean isFromLibrary(String className) {
        return className.startsWith("org.springframework.") || className.startsWith("org.springdoc.");
    }

    static void verify(HandlerMethod method, Set<String> declaredPermissions) {
        if (declaredOn(method) instanceof RequiresPermission required && !declaredPermissions.contains(required.value())) {
            throw new IllegalStateException(method + " requires the undeclared permission " + required.value());
        }
    }

    private static Annotation declaredOn(HandlerMethod method) {
        List<Annotation> found = Stream.of(PublicEndpoint.class, SignedInEndpoint.class, RequiresPermission.class)
                .<Annotation>map(method::getMethodAnnotation).filter(a -> a != null).toList();
        if (found.size() != 1) {
            throw new IllegalStateException(method
                    + " must have exactly one of @PublicEndpoint, @SignedInEndpoint or @RequiresPermission");
        }
        return found.getFirst();
    }
}
