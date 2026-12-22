package com.rdev.hris.identity.api;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationApiTest extends ApiTest {

    private static final String COOKIE = "__Secure-hris-refresh";

    private MvcResult browserLogin(String email) throws Exception {
        return expect(200, call(HttpMethod.POST, "/auth/login", null, """
                {"email": "%s", "password": "%s"}""".formatted(email, PASSWORD)));
    }

    private MvcResult browserRefresh(Cookie cookie, String origin) throws Exception {
        var request = anonymous(HttpMethod.POST, "/auth/refresh", null).cookie(cookie);
        return perform(origin == null ? request : request.header("Origin", origin));
    }

    @Test
    void browsersGetTheRefreshTokenOnlyAsAProtectedCookie() throws Exception {
        String email = uniqueEmail();
        activeUser(email);
        MvcResult login = browserLogin(email);
        Cookie cookie = login.getResponse().getCookie(COOKIE);
        assertFalse(body(login).contains("refreshToken"));
        assertFalse(body(login).contains(cookie.getValue()));
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.getSecure());
        assertEquals("/api/v1/auth", cookie.getPath());
        assertTrue(login.getResponse().getHeader("Set-Cookie").contains("SameSite=Strict"));
        assertTrue(login.getResponse().getHeader("Cache-Control").contains("no-store"));

        expectProblem(401, "auth.invalid_refresh_token", browserRefresh(cookie, null));
        expect(403, browserRefresh(cookie, "https://evil.test"));
        MvcResult refreshed = expect(200, browserRefresh(cookie, "https://hris.test"));
        assertNotEquals(cookie.getValue(), refreshed.getResponse().getCookie(COOKIE).getValue());

        String token = json(refreshed, "$.accessToken");
        MvcResult logout = expect(204, call(HttpMethod.POST, "/auth/logout", token, null));
        assertEquals(0, logout.getResponse().getCookie(COOKIE).getMaxAge());
        expectProblem(401, "auth.unauthenticated", call(HttpMethod.GET, "/me", token, null));
    }

    @Test
    void refreshWorksAlthoughTheAccessTokenInTheHeaderIsNoLongerValid() throws Exception {
        String email = uniqueEmail();
        activeUser(email);
        String refreshToken = json(login(email, PASSWORD), "$.refreshToken");
        MvcResult result = call(HttpMethod.POST, "/auth/refresh", "not.a.token", """
                {"refreshToken": "%s"}""".formatted(refreshToken));
        expect(200, result);
        assertNotEquals(refreshToken, json(result, "$.refreshToken"));
    }

    @Test
    void corsAllowsOnlyListedOrigins() throws Exception {
        for (String origin : new String[]{"https://hris.test", "https://evil.test"}) {
            MvcResult preflight = perform(anonymous(HttpMethod.OPTIONS, "/users", null)
                    .header("Origin", origin).header("Access-Control-Request-Method", "GET")
                    .header("Access-Control-Request-Headers", "Authorization"));
            boolean allowed = origin.equals("https://hris.test");
            expect(allowed ? 200 : 403, preflight);
            assertEquals(allowed ? origin : null, preflight.getResponse().getHeader("Access-Control-Allow-Origin"));
        }
    }

    @Test
    void loginFailuresAreIdenticalForKnownAndUnknownAccounts() throws Exception {
        String email = uniqueEmail();
        activeUser(email);
        String invited = uniqueEmail();
        invite(invited);
        String expected = null;
        for (String candidate : new String[]{email, invited, uniqueEmail(), "not-an-email"}) {
            MvcResult failure = expectProblem(401, "auth.invalid_credentials", login(candidate, "wrong-passphrase"));
            String withoutTraceId = body(failure).replace((String) json(failure, "$.traceId"), "");
            expected = expected == null ? withoutTraceId : expected;
            assertEquals(expected, withoutTraceId);
        }
    }

    @Test
    void forcedPasswordChangeLeavesOnlyTheNecessaryEndpointsOpen() throws Exception {
        String email = uniqueEmail();
        String id = activeUser(email, "Super Admin");
        jdbc.sql("update identity.identity_user set must_change_password = true where id = :id")
                .param("id", UUID.fromString(id)).update();
        MvcResult login = login(email, PASSWORD);
        String token = json(login, "$.accessToken");
        assertEquals(true, json(login, "$.passwordChangeRequired"));

        expect(200, call(HttpMethod.GET, "/me", token, null));
        expectProblem(403, "auth.password_change_required", call(HttpMethod.GET, "/me/sessions", token, null));
        expectProblem(403, "auth.password_change_required", call(HttpMethod.GET, "/users", token, null));
        expect(204, call(HttpMethod.POST, "/auth/change-password", token, """
                {"currentPassword": "%s", "newPassword": "my-new-secret-phrase"}""".formatted(PASSWORD)));

        MvcResult refreshed = expect(200, call(HttpMethod.POST, "/auth/refresh", null, """
                {"refreshToken": "%s"}""".formatted((String) json(login, "$.refreshToken"))));
        expect(200, call(HttpMethod.GET, "/users", json(refreshed, "$.accessToken"), null));
    }

    @Test
    void forgottenPasswordCanBeReset() throws Exception {
        String email = uniqueEmail();
        activeUser(email);
        expect(202, call(HttpMethod.POST, "/auth/forgot-password", null, "{\"email\": \"" + email + "\"}"));
        String token = deliveredToken(email);
        expectProblem(400, "identity.password_too_short", call(HttpMethod.POST, "/auth/reset-password", null, """
                {"token": "%s", "newPassword": "short"}""".formatted(token)));
        String reset = """
                {"token": "%s", "newPassword": "my-new-secret-phrase"}""".formatted(token);
        expect(204, call(HttpMethod.POST, "/auth/reset-password", null, reset));
        expectProblem(400, "auth.invalid_token", call(HttpMethod.POST, "/auth/reset-password", null, reset));
        expect(200, login(email, "my-new-secret-phrase"));
    }

    @Test
    void rateLimitsApplyPerIpAndPerAccount() throws Exception {
        for (int i = 1; i <= 11; i++) {
            MvcResult result = perform(anonymous(HttpMethod.POST, "/auth/login", """
                    {"email": "nobody@hris.test", "password": "wrong-passphrase"}""").with(r -> {
                r.setRemoteAddr("192.0.2.1");
                return r;
            }));
            if (i <= 10) {
                expect(401, result);
            } else {
                expectProblem(429, "request.rate_limited", result);
                int retryAfter = Integer.parseInt(result.getResponse().getHeader("Retry-After"));
                assertTrue(retryAfter >= 1 && retryAfter <= 60);
            }
        }
        String unknown = uniqueEmail();
        for (int i = 1; i <= 4; i++) {
            String spelling = i % 2 == 0 ? unknown : unknown.toUpperCase();
            expect(i <= 3 ? 202 : 429, call(HttpMethod.POST, "/auth/forgot-password", null,
                    "{\"email\": \"" + spelling + "\"}"));
        }
    }
}
