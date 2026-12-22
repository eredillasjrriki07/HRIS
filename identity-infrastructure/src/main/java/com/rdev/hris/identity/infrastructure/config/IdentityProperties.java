package com.rdev.hris.identity.infrastructure.config;

import com.rdev.hris.identity.application.bootstrap.InitialAdmin;
import com.rdev.hris.identity.application.shared.IdentitySettings;
import com.rdev.hris.identity.domain.session.SessionPolicy;
import com.rdev.hris.identity.domain.user.LockoutPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

/**
 * Settings under "hris.identity". Defaults are those of spec Appendix C.
 *
 * @param initialAdmin needed only for the very first start, while no user exists
 */
@Validated
@ConfigurationProperties("hris.identity")
public record IdentityProperties(
        @NotNull @Valid Jwt jwt,
        @NotNull @Valid Mail mail,
        @DefaultValue Session session,
        @DefaultValue Lockout lockout,
        @DefaultValue Database database,
        InitialAdmin initialAdmin) {

    /**
     * @param signingKeyId        "kid" of the key that signs new tokens
     * @param signingKey          its PKCS#8 PEM private key, e.g. file:/run/secrets/jwt-private.pem
     * @param publicKeys          PEM public keys by "kid": the signing key's, plus older ones still being phased out
     * @param accessTokenLifetime lifetime of an access token
     */
    public record Jwt(@NotBlank String issuer, @NotBlank String audience, @NotBlank String signingKeyId,
                      @NotNull Resource signingKey, @NotEmpty Map<String, Resource> publicKeys,
                      @DefaultValue("15m") Duration accessTokenLifetime) {
    }

    /** The one-time token is appended to both URLs as "#token=...". */
    public record Mail(@NotBlank String from, @NotNull URI acceptInvitationUrl, @NotNull URI resetPasswordUrl) {
    }

    public record Session(@DefaultValue("7d") Duration refreshTokenLifetime, @DefaultValue("30d") Duration absoluteCap,
                          @DefaultValue("10s") Duration reuseGraceWindow, @DefaultValue("1") int maxGraceReuses) {
    }

    public record Lockout(@DefaultValue("5") int maxFailedAttempts, @DefaultValue("15m") Duration duration) {
    }

    /** @param appRole database role the application connects as, when Flyway runs as a different one */
    public record Database(@DefaultValue("") String appRole) {
    }

    IdentitySettings toSettings() {
        return new IdentitySettings(jwt.accessTokenLifetime(),
                new SessionPolicy(session.refreshTokenLifetime(), session.absoluteCap(), session.reuseGraceWindow(),
                        session.maxGraceReuses()),
                new LockoutPolicy(lockout.maxFailedAttempts(), lockout.duration()));
    }
}
