package com.rdev.hris.identity.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AdministrationApiTest extends ApiTest {

    @Test
    void userLifecycleOverHttp() throws Exception {
        String email = uniqueEmail();
        String id = activeUser(email, "Auditor");
        String token = json(login(email, PASSWORD), "$.accessToken");
        assertEquals(List.of("Auditor"), json(call(HttpMethod.GET, "/me", token, null), "$.roles"));

        MvcResult read = expect(200, call(HttpMethod.GET, "/users/" + id, admin, null));
        String etag = read.getResponse().getHeader("ETag");
        String rename = "{\"displayName\": \"Renamed\"}";
        expectProblem(400, "request.bad_request", call(HttpMethod.PUT, "/users/" + id, admin, rename));
        expectProblem(400, "request.invalid_if_match",
                perform(as(admin, HttpMethod.PUT, "/users/" + id, rename).header("If-Match", "*")));
        MvcResult updated = expect(200, perform(as(admin, HttpMethod.PUT, "/users/" + id, rename).header("If-Match", etag)));
        assertEquals("Renamed", json(updated, "$.displayName"));
        assertNotEquals(etag, updated.getResponse().getHeader("ETag"));
        expectProblem(409, "identity.concurrency_conflict",
                perform(as(admin, HttpMethod.PUT, "/users/" + id, rename).header("If-Match", etag)));

        expect(204, call(HttpMethod.POST, "/users/" + id + "/deactivate", admin, null));
        expectProblem(401, "auth.unauthenticated", call(HttpMethod.GET, "/me", token, null));
        expect(204, call(HttpMethod.POST, "/users/" + id + "/reactivate", admin, null));
        String again = json(login(email, PASSWORD), "$.accessToken");
        expect(204, call(HttpMethod.DELETE, "/users/" + id + "/sessions", admin, null));
        expect(401, call(HttpMethod.GET, "/me", again, null));

        MvcResult found = expect(200, call(HttpMethod.GET, "/users?search=" + email + "&sort=createdAt,desc", admin, null));
        assertEquals(1, (int) json(found, "$.totalItems"));
        assertEquals(List.of("Auditor"), json(found, "$.items[0].roles"));
        found = expect(200, call(HttpMethod.GET, "/users?lockedOut=true&search=" + email, admin, null));
        assertEquals(0, (int) json(found, "$.totalItems"));
        assertTrue((int) json(expect(200, call(HttpMethod.GET, "/users/status-counts", admin, null)), "$.active") >= 1);
        expectProblem(409, "identity.email_taken", call(HttpMethod.POST, "/users", admin,
                "{\"email\": \"" + email.toUpperCase() + "\", \"displayName\": \"Twin\"}"));
    }

    @Test
    void rolesOverHttp() throws Exception {
        String name = "Role " + UUID.randomUUID();
        MvcResult created = expect(201, call(HttpMethod.POST, "/roles", admin, """
                {"name": "%s", "permissions": ["identity.users.view"]}""".formatted(name)));
        String path = "/roles/" + json(created, "$.id");
        assertEquals("/api/v1" + path, created.getResponse().getHeader("Location"));
        MvcResult replaced = expect(200, perform(as(admin, HttpMethod.PUT, path + "/permissions", """
                {"permissions": ["identity.roles.view"]}""").header("If-Match", "\"0\"")));
        assertEquals(List.of("identity.roles.view"), json(replaced, "$.permissions"));
        expectProblem(400, "identity.unknown_permission", perform(as(admin, HttpMethod.PUT, path + "/permissions", """
                {"permissions": ["identity.roles.veiw"]}""")
                .header("If-Match", replaced.getResponse().getHeader("ETag"))));
        expect(204, call(HttpMethod.DELETE, path, admin, null));
        expectProblem(404, "identity.role_not_found", call(HttpMethod.GET, path, admin, null));
    }

    @Test
    void badRequestsHaveTheStandardErrorFormat() throws Exception {
        MvcResult invalid = expectProblem(400, "request.validation_failed",
                call(HttpMethod.POST, "/users", admin, "{\"email\": \" \"}"));
        assertEquals(2, ((List<?>) json(invalid, "$.errors")).size());
        expectProblem(400, "request.bad_request", call(HttpMethod.POST, "/users", admin, "{not json"));
        expectProblem(400, "request.bad_request", call(HttpMethod.GET, "/users/not-a-uuid", admin, null));
        expectProblem(400, "identity.invalid_page", call(HttpMethod.GET, "/users?size=101", admin, null));
        expectProblem(400, "request.invalid_sort", call(HttpMethod.GET, "/users?sort=passwordHash", admin, null));
        expectProblem(404, "request.not_found", call(HttpMethod.GET, "/no-such-thing", admin, null));
        expectProblem(405, "request.method_not_allowed", call(HttpMethod.DELETE, "/users", admin, null));
        expectProblem(401, "auth.unauthenticated", call(HttpMethod.GET, "/no-such-thing", null, null));
    }

    @Test
    void deniedAccessIsGenericForTheCallerAndDetailedInTheAuditLog() throws Exception {
        String email = uniqueEmail();
        String id = activeUser(email, "User Admin");
        String token = json(login(email, PASSWORD), "$.accessToken");

        MvcResult denied = expectProblem(403, "auth.forbidden", call(HttpMethod.GET, "/audit-logs", token, null));
        assertFalse(body(denied).contains("identity.audit.view"));
        MvcResult escalation = expectProblem(403, "identity.privilege_escalation",
                call(HttpMethod.POST, "/users/" + id + "/role-assignments", token,
                        "{\"roleId\": \"" + roleId("Auditor") + "\"}"));
        assertFalse(body(escalation).contains("identity.audit.view"));

        MvcResult log = expect(200, call(HttpMethod.GET, "/audit-logs?action=AccessDenied&actorId=" + id, admin, null));
        assertEquals(2, (int) json(log, "$.totalItems"));
        assertEquals(List.of("identity.audit.view"), json(log, "$.items[0].details.missingPermissions"));
        assertEquals("identity.audit.view", json(log, "$.items[1].details.requiredPermission"));
        assertEquals((String) json(denied, "$.traceId"), json(log, "$.items[1].request.correlationId"));
        assertEquals(email, json(log, "$.items[1].actorEmail"));
        assertEquals("Some One", json(log, "$.items[1].actorName"));
        MvcResult byEmail = expect(200, call(HttpMethod.GET, "/audit-logs?action=AccessDenied&search=" + email, admin, null));
        assertEquals(2, (int) json(byEmail, "$.totalItems"));
    }

    @Test
    void correlationIdsAreAcceptedOnlyIfTheyAreSafe() throws Exception {
        MvcResult accepted = perform(as(admin, HttpMethod.GET, "/me", null).header("X-Correlation-Id", "abc-12345"));
        assertEquals("abc-12345", accepted.getResponse().getHeader("X-Correlation-Id"));
        MvcResult replaced = perform(as(admin, HttpMethod.GET, "/me", null).header("X-Correlation-Id", "x y <script>"));
        assertDoesNotThrow(() -> UUID.fromString(replaced.getResponse().getHeader("X-Correlation-Id")));
    }
}
