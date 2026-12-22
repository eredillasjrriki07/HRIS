package com.rdev.hris.identity.infrastructure.security;

import com.rdev.hris.identity.application.port.AccessTokenIssuer;
import com.rdev.hris.identity.infrastructure.TestKeys;
import com.rdev.hris.identity.infrastructure.config.IdentityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import com.rdev.hris.identity.application.port.AccessRevocationCache;

import java.security.Key;
import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtConfigurationTest {

    private static final KeyPair OLD = TestKeys.generate("secp256r1");
    private static final KeyPair NEW = TestKeys.generate("secp256r1");

    private final JwtConfiguration configuration = new JwtConfiguration();
    private final AccessRevocationCache nothingRevoked = new AccessRevocationCache() {
        public boolean isRevoked(UUID userId, UUID sessionId) { return false; }
        public void userDeactivated(UUID userId) { }
        public void userReactivated(UUID userId) { }
        public void sessionRevoked(UUID sessionId) { }
        public void rebuild(Set<UUID> users, Set<UUID> sessions) { }
    };

    private static Resource pem(String label, Key key) {
        return new FileSystemResource(TestKeys.writePem(label, key));
    }

    private static IdentityProperties properties(String issuer, String audience, String kid, KeyPair signing,
                                                 Map<String, KeyPair> verification) {
        Map<String, Resource> publicKeys = verification.entrySet().stream().collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey, e -> pem("PUBLIC KEY", e.getValue().getPublic())));
        return new IdentityProperties(new IdentityProperties.Jwt(issuer, audience, kid,
                pem("PRIVATE KEY", signing.getPrivate()), publicKeys, Duration.ofMinutes(15)), null, null, null, null, null);
    }

    private String token(IdentityProperties properties, boolean passwordChange, Instant issuedAt) {
        AccessTokenIssuer issuer = configuration.accessTokenIssuer(properties);
        return issuer.issue(UUID.randomUUID(), UUID.randomUUID(), passwordChange, issuedAt, issuedAt.plusSeconds(900));
    }

    @Test
    void tokensOfTheOldKeyStayValidDuringRotation() {
        String oldToken = token(properties("iss", "aud", "old", OLD, Map.of("old", OLD)), true, Instant.now());
        JwtDecoder rotated = configuration.jwtDecoder(
                properties("iss", "aud", "new", NEW, Map.of("old", OLD, "new", NEW)), nothingRevoked);
        Jwt jwt = rotated.decode(oldToken);
        assertEquals(true, jwt.getClaim(JwtConfiguration.PASSWORD_CHANGE_REQUIRED));

        JwtDecoder retired = configuration.jwtDecoder(
                properties("iss", "aud", "new", NEW, Map.of("new", NEW)), nothingRevoked);
        assertThrows(JwtException.class, () -> retired.decode(oldToken));
    }

    @Test
    void wrongIssuerAudienceSignatureOrExpiryIsRejected() {
        JwtDecoder decoder = configuration.jwtDecoder(properties("iss", "aud", "k", NEW, Map.of("k", NEW)), nothingRevoked);
        Instant now = Instant.now();
        assertNotNull(decoder.decode(token(properties("iss", "aud", "k", NEW, Map.of("k", NEW)), false, now)));
        assertThrows(JwtException.class,
                () -> decoder.decode(token(properties("other", "aud", "k", NEW, Map.of("k", NEW)), false, now)));
        assertThrows(JwtException.class,
                () -> decoder.decode(token(properties("iss", "other", "k", NEW, Map.of("k", NEW)), false, now)));
        assertThrows(JwtException.class,
                () -> decoder.decode(token(properties("iss", "aud", "k", OLD, Map.of("k", OLD)), false, now)));
        assertThrows(JwtException.class, () -> decoder.decode(
                token(properties("iss", "aud", "k", NEW, Map.of("k", NEW)), false, now.minus(Duration.ofHours(1)))));
        assertThrows(JwtException.class, () -> decoder.decode("eyJhbGciOiJub25lIn0.eyJzdWIiOiJ4In0."));
    }

    @Test
    void misconfiguredKeysStopTheApplication() {
        assertThrows(IllegalStateException.class,
                () -> configuration.accessTokenIssuer(properties("iss", "aud", "k", OLD, Map.of("k", NEW))));
        assertThrows(IllegalStateException.class,
                () -> configuration.accessTokenIssuer(properties("iss", "aud", "missing", NEW, Map.of("k", NEW))));
        KeyPair wrongCurve = TestKeys.generate("secp384r1");
        assertThrows(IllegalStateException.class,
                () -> configuration.accessTokenIssuer(properties("iss", "aud", "k", wrongCurve, Map.of("k", wrongCurve))));
    }
}
