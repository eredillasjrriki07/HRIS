package com.rdev.hris;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

class HrisApplicationTests extends ApplicationTest {

    @Test
    void healthIsPublicWithoutDetailsAndNothingElseOutsideTheApiIs() throws Exception {
        for (String path : new String[]{"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"}) {
            HttpResponse<String> health = send("GET", path, null);
            assertEquals(200, health.statusCode(), path);
            assertTrue(health.body().contains("\"UP\""));
            assertFalse(health.body().contains("PostgreSQL"));
        }
        for (String path : new String[]{"/", "/actuator", "/actuator/env", "/actuator/heapdump", "/error", "/index.html",
                "/scalar", "/scalar/scalar.js", "/v3/api-docs", "/v3/api-docs.yaml"}) {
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
