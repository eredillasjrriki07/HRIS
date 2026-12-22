package com.rdev.hris.identity.api.auth;

import com.rdev.hris.identity.api.auth.AuthRequests.AcceptInvitation;
import com.rdev.hris.identity.api.auth.AuthRequests.ChangePassword;
import com.rdev.hris.identity.api.auth.AuthRequests.ForgotPassword;
import com.rdev.hris.identity.api.auth.AuthRequests.Login;
import com.rdev.hris.identity.api.auth.AuthRequests.Refresh;
import com.rdev.hris.identity.api.auth.AuthRequests.ResetPassword;
import com.rdev.hris.identity.api.auth.AuthRequests.TokenTransport;
import com.rdev.hris.identity.api.web.RateLimiter;
import com.rdev.hris.identity.application.auth.AuthTokens;
import com.rdev.hris.identity.application.auth.AuthenticationService;
import com.rdev.hris.identity.application.auth.PasswordService;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.user.InvitationService;
import com.rdev.hris.identity.contracts.access.PublicEndpoint;
import com.rdev.hris.identity.contracts.access.SignedInEndpoint;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;

@RestController
@RequestMapping(AuthController.PATH)
class AuthController {

    static final String PATH = "/api/v1/auth";
    /** Browsers only accept a "__Secure-" cookie if it is marked Secure and was set over HTTPS. */
    static final String REFRESH_COOKIE = "__Secure-hris-refresh";

    private final AuthenticationService authentication;
    private final PasswordService passwords;
    private final InvitationService invitations;
    private final SessionService sessions;
    private final RateLimiter rateLimiter;
    private final Clock clock;

    AuthController(AuthenticationService authentication, PasswordService passwords, InvitationService invitations,
                   SessionService sessions, RateLimiter rateLimiter, Clock clock) {
        this.authentication = authentication;
        this.passwords = passwords;
        this.invitations = invitations;
        this.sessions = sessions;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @PostMapping("/login")
    @PublicEndpoint
    ResponseEntity<TokenResponse> login(@Valid @RequestBody Login body, HttpServletRequest request) {
        rateLimiter.login(request.getRemoteAddr());
        return respond(authentication.login(body.email(), body.password()), body.tokenTransport());
    }

    /** Takes the refresh token from the body if there is one, otherwise from the cookie, and answers the same way. */
    @PostMapping("/refresh")
    @PublicEndpoint
    ResponseEntity<TokenResponse> refresh(@RequestBody(required = false) Refresh body,
                                          @CookieValue(name = REFRESH_COOKIE, required = false) String cookie,
                                          @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin,
                                          HttpServletRequest request) {
        rateLimiter.refresh(request.getRemoteAddr());
        if (body != null && body.refreshToken() != null) {
            return respond(authentication.refresh(body.refreshToken()), TokenTransport.BODY);
        }
        if (origin == null) {
            // Browsers always send Origin with a POST, and the CORS filter has already checked its value.
            throw IdentityErrors.invalidRefreshToken();
        }
        return respond(authentication.refresh(cookie), TokenTransport.COOKIE);
    }

    @PostMapping("/accept-invitation")
    @PublicEndpoint
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void acceptInvitation(@Valid @RequestBody AcceptInvitation body) {
        invitations.accept(body.token(), body.password());
    }

    @PostMapping("/forgot-password")
    @PublicEndpoint
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgotPassword(@Valid @RequestBody ForgotPassword body) {
        rateLimiter.forgotPassword(body.email());
        passwords.forgotPassword(body.email());
    }

    @PostMapping("/reset-password")
    @PublicEndpoint
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetPassword body) {
        passwords.resetPassword(body.token(), body.newPassword());
    }

    @PostMapping("/logout")
    @SignedInEndpoint(allowedDuringPasswordChange = true)
    ResponseEntity<Void> logout() {
        sessions.logout();
        return signedOut();
    }

    @PostMapping("/logout-all")
    @SignedInEndpoint
    ResponseEntity<Void> logoutAll() {
        sessions.logoutAll();
        return signedOut();
    }

    /** Afterwards the client must refresh once if its access token said that a password change was required. */
    @PostMapping("/change-password")
    @SignedInEndpoint(allowedDuringPasswordChange = true)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody ChangePassword body) {
        passwords.changePassword(body.currentPassword(), body.newPassword());
    }

    private ResponseEntity<TokenResponse> respond(AuthTokens tokens, TokenTransport transport) {
        if (transport == TokenTransport.BODY) {
            return ResponseEntity.ok(TokenResponse.withRefreshToken(tokens));
        }
        Duration lifetime = Duration.between(clock.instant(), tokens.refreshTokenExpiresAt());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken(), lifetime))
                .body(TokenResponse.withoutRefreshToken(tokens));
    }

    private static ResponseEntity<Void> signedOut() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO)).build();
    }

    private static String refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true).secure(true).sameSite("Strict").path(PATH).maxAge(maxAge)
                .build().toString();
    }
}
