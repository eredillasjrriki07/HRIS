package com.rdev.hris;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** Starts the application as it is deployed, with a real web server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class HrisApplicationTests {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void environment(DynamicPropertyRegistry registry) throws Exception {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("hris.identity.outbox.enabled", () -> "false");
        registry.add("hris.identity.mail.from", () -> "no-reply@hris.test");
        registry.add("hris.identity.mail.accept-invitation-url", () -> "https://hris.test/accept-invitation");
        registry.add("hris.identity.mail.reset-password-url", () -> "https://hris.test/reset-password");
        registry.add("hris.identity.initial-admin.email", () -> "admin@hris.test");
        registry.add("hris.identity.initial-admin.display-name", () -> "Admin");
        registry.add("hris.identity.initial-admin.password", () -> "initial-admin-secret");
        registry.add("hris.identity.jwt.issuer", () -> "https://hris.test");
        registry.add("hris.identity.jwt.audience", () -> "hris-api");
        registry.add("hris.identity.jwt.signing-key-id", () -> "k1");
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keys = generator.generateKeyPair();
        String privateKey = pem("PRIVATE KEY", keys.getPrivate());
        String publicKey = pem("PUBLIC KEY", keys.getPublic());
        registry.add("hris.identity.jwt.signing-key", () -> privateKey);
        registry.add("hris.identity.jwt.public-keys.k1", () -> publicKey);
    }

    private static String pem(String label, Key key) throws IOException {
        Path file = Files.createTempFile("hris-test-key", ".pem");
        file.toFile().deleteOnExit();
        Files.writeString(file, "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder().encodeToString(key.getEncoded()) + "\n-----END " + label + "-----\n");
        return file.toUri().toString();
    }

    @Value("${local.server.port}")
    private int port;
    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
                .build(), BodyHandlers.ofString());
    }

    @Test
    void healthIsPublicWithoutDetailsAndNothingElseOutsideTheApiIs() throws Exception {
        for (String path : new String[]{"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"}) {
            HttpResponse<String> health = send("GET", path, null);
            assertEquals(200, health.statusCode(), path);
            assertTrue(health.body().contains("\"UP\""));
            assertFalse(health.body().contains("PostgreSQL"));
        }
        for (String path : new String[]{"/", "/actuator", "/actuator/env", "/actuator/heapdump", "/error", "/index.html"}) {
            assertEquals(403, send("GET", path, null).statusCode(), path);
        }
    }

    @Test
    void apiAnswersOverHttp() throws Exception {
        HttpResponse<String> me = send("GET", "/api/v1/me", null);
        assertEquals(401, me.statusCode());
        assertEquals("application/problem+json", me.headers().firstValue("Content-Type").orElseThrow());
        assertTrue(me.body().contains("auth.unauthenticated"));

        HttpResponse<String> login = send("POST", "/api/v1/auth/login",
                "{\"email\": \"admin@hris.test\", \"password\": \"initial-admin-secret\"}");
        assertEquals(200, login.statusCode());
        assertTrue(login.body().contains("\"passwordChangeRequired\":true"));
        assertTrue(login.headers().firstValue("Set-Cookie").orElseThrow().contains("HttpOnly"));
    }
}
