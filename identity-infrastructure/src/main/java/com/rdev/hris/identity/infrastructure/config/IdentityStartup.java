package com.rdev.hris.identity.infrastructure.config;

import com.rdev.hris.identity.application.bootstrap.IdentityBootstrap;
import com.rdev.hris.identity.contracts.permission.PermissionDeclarationProvider;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Runs after all beans exist but before the web server accepts requests. A failure stops the application. */
@Component
class IdentityStartup implements SmartLifecycle {

    private final IdentityBootstrap bootstrap;
    private final List<PermissionDeclarationProvider> permissionProviders;
    private final IdentityProperties properties;
    private volatile boolean running;

    IdentityStartup(IdentityBootstrap bootstrap, List<PermissionDeclarationProvider> permissionProviders,
                    IdentityProperties properties) {
        this.bootstrap = bootstrap;
        this.permissionProviders = permissionProviders;
        this.properties = properties;
    }

    @Override
    public void start() {
        bootstrap.run(permissionProviders, Optional.ofNullable(properties.initialAdmin()));
        running = true;
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** Lower phases start first; the web server uses a phase close to Integer.MAX_VALUE. */
    @Override
    public int getPhase() {
        return 0;
    }
}
