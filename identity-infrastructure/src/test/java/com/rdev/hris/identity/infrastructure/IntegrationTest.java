package com.rdev.hris.identity.infrastructure;

import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.application.auth.AuthenticationService;
import com.rdev.hris.identity.application.port.RoleRepository;
import com.rdev.hris.identity.application.port.UserRepository;
import com.rdev.hris.identity.application.user.InvitationService;
import com.rdev.hris.identity.domain.exception.DomainException;
import com.rdev.hris.identity.domain.user.Email;
import com.rdev.hris.identity.infrastructure.messaging.OutboxPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** One PostgreSQL container and one application context, shared by all subclasses. Flyway runs as the owner, the application as "hris_app". */
@SpringBootTest(classes = TestApplication.class)
abstract class IntegrationTest {

    static final String PASSWORD = "a-perfectly-fine-passphrase";
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18-alpine").withInitScript("create-app-role.sql");
    private static final KeyPair KEY = TestKeys.generate("secp256r1");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "hris_app");
        registry.add("spring.datasource.password", () -> "app-secret");
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
        registry.add("hris.identity.jwt.signing-key", () -> TestKeys.writePem("PRIVATE KEY", KEY.getPrivate()).toUri().toString());
        registry.add("hris.identity.jwt.public-keys.k1", () -> TestKeys.writePem("PUBLIC KEY", KEY.getPublic()).toUri().toString());
    }

    @Autowired TestApplication.TestActor actor;
    @Autowired TestApplication.CapturingMailSender mail;
    @Autowired AuthenticationService authentication;
    @Autowired InvitationService invitations;
    @Autowired OutboxPublisher outbox;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired JdbcClient jdbc;

    UUID adminId;

    @BeforeEach
    void startAnonymously() {
        adminId = users.findByEmail(Email.of("admin@hris.test")).orElseThrow().id();
        mail.broken = false;
        actor.signOut();
    }

    static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@hris.test";
    }

    /** Publishes the Outbox and returns the token in the newest mail to this address. */
    String deliveredToken(String email) {
        outbox.publishPending();
        String text = mail.sent.stream().filter(m -> m.getTo()[0].equals(email)).toList().getLast().getText();
        return text.substring(text.indexOf("#token=") + 7).lines().findFirst().orElseThrow();
    }

    UUID activeUser(String email, String... roleNames) {
        actor.signIn(adminId, null);
        UUID id = invitations.invite(email, "Some One", Arrays.stream(roleNames)
                .map(name -> roles.findByName(name).orElseThrow().id()).collect(Collectors.toSet()));
        actor.signOut();
        invitations.accept(deliveredToken(email), PASSWORD);
        return id;
    }

    AuthTokens signIn(String email, String password) {
        AuthTokens tokens = authentication.login(email, password);
        Jwt jwt = jwtDecoder.decode(tokens.accessToken());
        actor.signIn(UUID.fromString(jwt.getSubject()), UUID.fromString(jwt.getClaimAsString("sid")));
        return tokens;
    }

    static void assertFails(String code, Executable action) {
        assertEquals(code, assertThrows(DomainException.class, action).code());
    }

    /** Runs all tasks at the same moment and returns "ok" or the error code of each. */
    static List<String> race(List<Callable<?>> tasks) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(tasks.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<?> task : tasks) {
                futures.add(executor.submit(() -> {
                    barrier.await();
                    try {
                        task.call();
                        return "ok";
                    } catch (DomainException e) {
                        return e.code();
                    }
                }));
            }
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
