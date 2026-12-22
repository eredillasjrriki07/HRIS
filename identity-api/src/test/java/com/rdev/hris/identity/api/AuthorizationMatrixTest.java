package com.rdev.hris.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Role x endpoint. The table repeats the specification on purpose instead of reading the annotations: changing an
 * endpoint's access must be a visible, deliberate change here as well.
 */
class AuthorizationMatrixTest extends ApiTest {

    private static final String PUBLIC = "public";
    private static final String SIGNED_IN = "signed in";

    private static final Map<String, String> ENDPOINTS = Map.ofEntries(
            Map.entry("POST /auth/login", PUBLIC),
            Map.entry("POST /auth/refresh", PUBLIC),
            Map.entry("POST /auth/accept-invitation", PUBLIC),
            Map.entry("POST /auth/forgot-password", PUBLIC),
            Map.entry("POST /auth/reset-password", PUBLIC),
            Map.entry("POST /auth/logout", SIGNED_IN),
            Map.entry("POST /auth/logout-all", SIGNED_IN),
            Map.entry("POST /auth/change-password", SIGNED_IN),
            Map.entry("GET /me", SIGNED_IN),
            Map.entry("GET /me/sessions", SIGNED_IN),
            Map.entry("DELETE /me/sessions/{id}", SIGNED_IN),
            Map.entry("GET /users", "identity.users.view"),
            Map.entry("GET /users/status-counts", "identity.users.view"),
            Map.entry("GET /users/{id}", "identity.users.view"),
            Map.entry("POST /users", "identity.users.invite"),
            Map.entry("POST /users/{id}/resend-invitation", "identity.users.invite"),
            Map.entry("PUT /users/{id}", "identity.users.edit"),
            Map.entry("POST /users/{id}/deactivate", "identity.users.deactivate"),
            Map.entry("POST /users/{id}/reactivate", "identity.users.deactivate"),
            Map.entry("POST /users/{id}/unlock", "identity.users.unlock"),
            Map.entry("POST /users/{id}/role-assignments", "identity.role-assignments.manage"),
            Map.entry("DELETE /users/{id}/role-assignments/{assignmentId}", "identity.role-assignments.manage"),
            Map.entry("DELETE /users/{id}/sessions", "identity.sessions.revoke"),
            Map.entry("GET /roles", "identity.roles.view"),
            Map.entry("GET /roles/{id}", "identity.roles.view"),
            Map.entry("POST /roles", "identity.roles.manage"),
            Map.entry("PUT /roles/{id}", "identity.roles.manage"),
            Map.entry("PUT /roles/{id}/permissions", "identity.roles.manage"),
            Map.entry("DELETE /roles/{id}", "identity.roles.manage"),
            Map.entry("GET /permissions", "identity.permissions.view"),
            Map.entry("GET /audit-logs", "identity.audit.view"));

    private static final Set<String> USER_ADMIN = Set.of("identity.users.view", "identity.users.invite",
            "identity.users.edit", "identity.users.deactivate", "identity.users.unlock",
            "identity.role-assignments.manage", "identity.roles.view", "identity.permissions.view",
            "identity.sessions.revoke");
    private static final Set<String> AUDITOR = Set.of("identity.users.view", "identity.roles.view",
            "identity.permissions.view", "identity.audit.view");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlers;

    @Test
    void theTableListsEveryEndpoint() {
        Set<String> actual = handlers.getHandlerMethods().entrySet().stream()
                .filter(e -> e.getValue().getBeanType().getName().startsWith("com.rdev.hris"))
                .map(e -> e.getKey().getMethodsCondition().getMethods().iterator().next() + " "
                        + e.getKey().getPatternValues().iterator().next().replace("/api/v1", ""))
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(new TreeSet<>(ENDPOINTS.keySet()), actual);
    }

    @Test
    void everyRoleReachesExactlyItsEndpoints() throws Exception {
        Map<String, Set<String>> roles = new LinkedHashMap<>();
        roles.put("", Set.of());
        roles.put("Auditor", AUDITOR);
        roles.put("User Admin", USER_ADMIN);
        for (var role : roles.entrySet()) {
            String email = uniqueEmail();
            activeUser(email, role.getKey().isEmpty() ? new String[0] : new String[]{role.getKey()});
            for (var endpoint : ENDPOINTS.entrySet()) {
                // A new session each time, because some endpoints end it.
                String token = endpoint.getKey().contains("logout")
                        ? json(login(email, PASSWORD), "$.accessToken") : tokenFor(email);
                boolean allowed = endpoint.getValue().equals(PUBLIC) || endpoint.getValue().equals(SIGNED_IN)
                        || role.getValue().contains(endpoint.getValue());
                check(endpoint.getKey(), token, allowed, role.getKey());
            }
        }
        for (var endpoint : ENDPOINTS.entrySet()) {
            if (!endpoint.getKey().contains("logout")) {
                check(endpoint.getKey(), admin, true, "Super Admin");
            }
            if (!endpoint.getValue().equals(PUBLIC)) {
                expectProblem(401, "auth.unauthenticated", send(endpoint.getKey(), null));
            }
        }
    }

    private String cachedEmail;
    private String cachedToken;

    private String tokenFor(String email) throws Exception {
        if (!email.equals(cachedEmail) || call(HttpMethod.GET, "/me", cachedToken, null).getResponse().getStatus() == 401) {
            cachedEmail = email;
            cachedToken = json(login(email, PASSWORD), "$.accessToken");
        }
        return cachedToken;
    }

    /** Requests are deliberately incomplete or about unknown IDs: 400 and 404 prove that access was granted. */
    private void check(String endpoint, String token, boolean allowed, String role) throws Exception {
        MvcResult result = send(endpoint, token);
        boolean denied = body(result).contains("auth.forbidden") || body(result).contains("auth.unauthenticated");
        assertEquals(allowed, !denied, () -> role + ": " + endpoint + " -> " + result.getResponse().getStatus());
        assertTrue(result.getResponse().getStatus() < 500, () -> endpoint + " -> " + body(result));
    }

    private MvcResult send(String endpoint, String token) throws Exception {
        String[] parts = endpoint.split(" ");
        HttpMethod method = HttpMethod.valueOf(parts[0]);
        String path = parts[1].replaceAll("\\{\\w+}", UUID.randomUUID().toString());
        String body = method == HttpMethod.POST || method == HttpMethod.PUT ? "{}" : null;
        return call(method, path, token, body);
    }
}
