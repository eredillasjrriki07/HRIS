package com.rdev.hris.identity.infrastructure.config;

import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.auth.AuthenticationService;
import com.rdev.hris.identity.application.auth.PasswordService;
import com.rdev.hris.identity.application.bootstrap.IdentityBootstrap;
import com.rdev.hris.identity.application.event.AccountEmailHandler;
import com.rdev.hris.identity.application.event.CacheInvalidator;
import com.rdev.hris.identity.application.event.DomainEventPublisher;
import com.rdev.hris.identity.application.permission.EffectivePermissionService;
import com.rdev.hris.identity.application.permission.GrantGuard;
import com.rdev.hris.identity.application.permission.IdentityPermissionDeclarations;
import com.rdev.hris.identity.application.permission.PermissionCatalogService;
import com.rdev.hris.identity.application.role.RoleService;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import com.rdev.hris.identity.application.token.OneTimeTokenService;
import com.rdev.hris.identity.application.user.InvitationService;
import com.rdev.hris.identity.application.user.SuperAdminGuard;
import com.rdev.hris.identity.application.user.UserAdministrationService;
import com.rdev.hris.identity.application.user.UserDirectoryService;
import com.rdev.hris.identity.application.user.UserQueryService;
import com.rdev.hris.identity.domain.user.CommonPasswords;
import com.rdev.hris.identity.domain.user.PasswordPolicy;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Turns the plain-Java use cases into Spring beans; their constructor arguments are the adapters in this module.
 * identity-api must provide the two request-bound ports: CurrentActor and RequestContextProvider.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityProperties.class)
@Import({
        PermissionCatalogService.class, EffectivePermissionService.class, GrantGuard.class,
        IdentityPermissionDeclarations.class, AuditService.class, CacheInvalidator.class, DomainEventPublisher.class,
        OneTimeTokenService.class, SessionService.class, AuthenticationService.class, PasswordService.class,
        InvitationService.class, SuperAdminGuard.class, UserAdministrationService.class, UserQueryService.class,
        UserDirectoryService.class, RoleService.class, AccountEmailHandler.class, IdentityBootstrap.class
})
class IdentityConfiguration {

    /** PostgreSQL stores microseconds; using the same precision keeps stored and in-memory times equal. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }

    @Bean
    IdentitySettings identitySettings(IdentityProperties properties) {
        return properties.toSettings();
    }

    @Bean
    PasswordPolicy passwordPolicy(CommonPasswords commonPasswords) {
        return new PasswordPolicy(commonPasswords);
    }

    @Bean
    FlywayConfigurationCustomizer identityFlywayPlaceholders(IdentityProperties properties) {
        return flyway -> {
            Map<String, String> placeholders = new HashMap<>(flyway.getPlaceholders());
            placeholders.put("identity_app_role", properties.database().appRole());
            flyway.placeholders(placeholders);
        };
    }
}
