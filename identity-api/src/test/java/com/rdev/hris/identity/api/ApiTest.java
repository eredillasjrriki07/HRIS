package com.rdev.hris.identity.api;

import com.jayway.jsonpath.JsonPath;
import com.rdev.hris.identity.infrastructure.messaging.OutboxPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The whole Identity module behind its HTTP interface, on a real PostgreSQL. */
@SpringBootTest(classes = ApiTest.TestApplication.class)
@AutoConfigureMockMvc
abstract class ApiTest {

    static final String ADMIN_PASSWORD = "admins-own-passphrase";
    static final String PASSWORD = "a-perfectly-fine-passphrase";
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    private static final AtomicInteger NEXT_IP = new AtomicInteger();

    static {
        POSTGRES.start();
    }

    @SpringBootApplication(scanBasePackages = "com.rdev.hris.identity")
    @EntityScan("com.rdev.hris.identity")
    static class TestApplication {
        final List<SimpleMailMessage> mails = new CopyOnWriteArrayList<>();

        @Bean
        JavaMailSender mailSender() {
            return new JavaMailSenderImpl() {
                @Override
                public void send(SimpleMailMessage... messages) {
                    mails.addAll(List.of(messages));
                }
            };
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair key = generator.generateKeyPair();
        String privateKey = pem("PRIVATE KEY", key.getPrivate());
        String publicKey = pem("PUBLIC KEY", key.getPublic());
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

    @Autowired MockMvc mvc;
    @Autowired OutboxPublisher outbox;
    @Autowired TestApplication application;
    @Autowired JdbcClient jdbc;

    /** Access token of the initial Super Admin, after the forced password change. */
    String admin;

    @BeforeEach
    void signInAdmin() throws Exception {
        MvcResult login = login("admin@hris.test", ADMIN_PASSWORD);
        if (login.getResponse().getStatus() == 401) {
            String first = json(login("admin@hris.test", "initial-admin-secret"), "$.accessToken");
            expect(204, call(HttpMethod.POST, "/auth/change-password", first, """
                    {"currentPassword": "initial-admin-secret", "newPassword": "%s"}""".formatted(ADMIN_PASSWORD)));
            login = login("admin@hris.test", ADMIN_PASSWORD);
        }
        admin = json(login, "$.accessToken");
    }

    /** From a new IP address each time, so that only the rate-limit tests run into rate limits. */
    static MockHttpServletRequestBuilder anonymous(HttpMethod method, String path, String body) {
        int n = NEXT_IP.incrementAndGet();
        MockHttpServletRequestBuilder builder = request(method, "/api/v1" + path).with(r -> {
            r.setRemoteAddr("10.1." + n / 250 + "." + n % 250);
            return r;
        });
        return body == null ? builder : builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    static MockHttpServletRequestBuilder as(String token, HttpMethod method, String path, String body) {
        return anonymous(method, path, body).header("Authorization", "Bearer " + token);
    }

    MvcResult call(HttpMethod method, String path, String token, String body) throws Exception {
        return perform(token == null ? anonymous(method, path, body) : as(token, method, path, body));
    }

    MvcResult perform(MockHttpServletRequestBuilder builder) throws Exception {
        return mvc.perform(builder).andReturn();
    }

    MvcResult login(String email, String password) throws Exception {
        return call(HttpMethod.POST, "/auth/login", null, """
                {"email": "%s", "password": "%s", "tokenTransport": "BODY"}""".formatted(email, password));
    }

    static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@hris.test";
    }

    String roleId(String name) throws Exception {
        List<String> ids = JsonPath.read(expect(200, call(HttpMethod.GET, "/roles", admin, null)).getResponse()
                .getContentAsString(), "$[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    String invite(String email, String... roleNames) throws Exception {
        StringBuilder ids = new StringBuilder();
        for (String name : roleNames) {
            ids.append(ids.isEmpty() ? "" : ",").append('"').append(roleId(name)).append('"');
        }
        return json(expect(201, call(HttpMethod.POST, "/users", admin, """
                {"email": "%s", "displayName": "Some One", "roleIds": [%s]}""".formatted(email, ids))), "$.id");
    }

    String deliveredToken(String email) {
        outbox.publishPending();
        String text = application.mails.stream().filter(m -> m.getTo()[0].equals(email)).toList().getLast().getText();
        return text.substring(text.indexOf("#token=") + 7).lines().findFirst().orElseThrow();
    }

    /** Returns the new user's ID. */
    String activeUser(String email, String... roleNames) throws Exception {
        String id = invite(email, roleNames);
        expect(204, call(HttpMethod.POST, "/auth/accept-invitation", null, """
                {"token": "%s", "password": "%s"}""".formatted(deliveredToken(email), PASSWORD)));
        return id;
    }

    static MvcResult expect(int status, MvcResult result) throws Exception {
        assertEquals(status, result.getResponse().getStatus(),
                () -> result.getRequest().getMethod() + " " + result.getRequest().getRequestURI() + " -> " + body(result));
        return result;
    }

    static MvcResult expectProblem(int status, String code, MvcResult result) throws Exception {
        expect(status, result);
        assertEquals("application/problem+json", result.getResponse().getContentType());
        assertEquals(code, json(result, "$.code"));
        assertEquals(result.getResponse().getHeader("X-Correlation-Id"), json(result, "$.traceId"));
        return result;
    }

    static String body(MvcResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    static <T> T json(MvcResult result, String path) {
        return JsonPath.read(body(result), path);
    }
}
