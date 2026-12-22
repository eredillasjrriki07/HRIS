package com.rdev.hris.identity.api.me;

import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.session.SessionView;
import com.rdev.hris.identity.application.user.ProfileView;
import com.rdev.hris.identity.application.user.UserQueryService;
import com.rdev.hris.identity.contracts.access.SignedInEndpoint;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me")
class MeController {

    private final UserQueryService users;
    private final SessionService sessions;

    MeController(UserQueryService users, SessionService sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    @GetMapping
    @SignedInEndpoint(allowedDuringPasswordChange = true)
    ProfileView me() {
        return users.me();
    }

    @GetMapping("/sessions")
    @SignedInEndpoint
    List<SessionView> sessions() {
        return sessions.listMine();
    }

    @DeleteMapping("/sessions/{id}")
    @SignedInEndpoint
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeSession(@PathVariable UUID id) {
        sessions.revokeMine(id);
    }
}
