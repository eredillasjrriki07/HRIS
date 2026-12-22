package com.rdev.hris;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

/** The API reference as the local profile turns it on. HrisApplicationTests checks that it is off otherwise. */
@TestPropertySource(properties = {"springdoc.api-docs.enabled=true", "scalar.enabled=true"})
class ApiDocumentationTests extends ApplicationTest {

    @Test
    void pageOpensWithoutSigningInAndMayOnlyTalkToThisApplication() throws Exception {
        HttpResponse<String> page = send("GET", "/scalar", null);
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("/v3/api-docs"));
        assertTrue(page.headers().firstValue("Content-Security-Policy").orElseThrow().contains("connect-src 'self'"));
        assertEquals(200, send("GET", "/scalar/scalar.js", null).statusCode());
    }

    @Test
    void descriptionListsTheEndpointsAndWhoMayCallThem() throws Exception {
        HttpResponse<String> description = send("GET", "/v3/api-docs", null);
        assertEquals(200, description.statusCode());
        for (String expected : new String[]{"/api/v1/auth/login", "/api/v1/me", "/api/v1/users", "/api/v1/roles",
                "\"scheme\":\"bearer\"", "Needs the permission `identity.users.view`.", "No sign-in needed."}) {
            assertTrue(description.body().contains(expected), expected);
        }
        assertFalse(description.body().contains("__Secure-hris-refresh"));
    }

    @Test
    void nothingElseBecomesPublic() throws Exception {
        assertEquals(401, send("GET", "/api/v1/users", null).statusCode());
        assertEquals(403, send("GET", "/", null).statusCode());
        assertEquals(403, send("POST", "/scalar", "{}").statusCode());
    }
}
