package com.rdev.hris.identity.infrastructure.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.rdev.hris.identity.application.port.AccessRevocationCache;
import com.rdev.hris.identity.application.port.AccessTokenIssuer;
import com.rdev.hris.identity.infrastructure.config.IdentityProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.interfaces.ECPublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * ES256 access tokens. To rotate keys: add the new public key, switch signing-key-id and signing-key to it, and remove
 * the old public key once the last token signed with it has expired.
 */
@Configuration(proxyBeanMethods = false)
class JwtConfiguration {

    static final String PASSWORD_CHANGE_REQUIRED = "pwd_change_required";

    @Bean
    AccessTokenIssuer accessTokenIssuer(IdentityProperties properties) {
        IdentityProperties.Jwt jwt = properties.jwt();
        ECKey publicKey = publicKeys(jwt).stream()
                .filter(key -> key.getKeyID().equals(jwt.signingKeyId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("hris.identity.jwt.public-keys has no entry for signing-key-id"));
        ECKey signingKey = new ECKey.Builder(publicKey).privateKey(PemKeys.readPrivate(jwt.signingKey())).build();
        requireMatchingPair(signingKey);
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.ES256).keyId(jwt.signingKeyId()).type("JWT").build();

        return (userId, sessionId, passwordChangeRequired, issuedAt, expiresAt) -> {
            JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                    .id(UUID.randomUUID().toString())
                    .issuer(jwt.issuer())
                    .audience(List.of(jwt.audience()))
                    .subject(userId.toString())
                    .claim("sid", sessionId.toString())
                    .issuedAt(issuedAt)
                    .expiresAt(expiresAt);
            if (passwordChangeRequired) {
                claims.claim(PASSWORD_CHANGE_REQUIRED, true);
            }
            return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        };
    }

    /** Also rejects tokens of deactivated users and revoked sessions, so revocation does not wait for expiry. */
    @Bean
    JwtDecoder jwtDecoder(IdentityProperties properties, AccessRevocationCache revocations) {
        IdentityProperties.Jwt jwt = properties.jwt();
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.ES256,
                new ImmutableJWKSet<>(new JWKSet(new ArrayList<JWK>(publicKeys(jwt))))));
        processor.setJWTClaimsSetVerifier((_, _) -> { }); // done by the validators below

        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtClaimValidator<>("exp", Objects::nonNull),
                new JwtTimestampValidator(),
                new JwtClaimValidator<Object>("iss", issuer -> issuer != null && jwt.issuer().equals(issuer.toString())),
                new JwtClaimValidator<List<String>>("aud", audience -> audience != null && audience.contains(jwt.audience())),
                new RevocationValidator(revocations)));
        return decoder;
    }

    private static List<ECKey> publicKeys(IdentityProperties.Jwt jwt) {
        List<ECKey> keys = new ArrayList<>();
        for (Map.Entry<String, Resource> entry : jwt.publicKeys().entrySet()) {
            ECPublicKey key = PemKeys.readPublic(entry.getValue());
            if (!Curve.P_256.equals(Curve.forECParameterSpec(key.getParams()))) {
                throw new IllegalStateException("JWT key " + entry.getKey() + " must use the P-256 curve");
            }
            keys.add(new ECKey.Builder(Curve.P_256, key).keyID(entry.getKey())
                    .algorithm(JWSAlgorithm.ES256).keyUse(KeyUse.SIGNATURE).build());
        }
        return keys;
    }

    /** Fails at startup instead of issuing tokens that nobody can verify. */
    private static void requireMatchingPair(ECKey key) {
        try {
            JWSObject probe = new JWSObject(new JWSHeader(JWSAlgorithm.ES256),
                    new Payload("probe"));
            probe.sign(new ECDSASigner(key));
            if (probe.verify(new ECDSAVerifier(key))) {
                return;
            }
        } catch (JOSEException e) {
            // reported below
        }
        throw new IllegalStateException("The JWT signing key does not match the public key for signing-key-id");
    }
}
