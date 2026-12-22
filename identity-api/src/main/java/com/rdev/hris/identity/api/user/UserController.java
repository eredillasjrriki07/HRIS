package com.rdev.hris.identity.api.user;

import com.rdev.hris.identity.api.user.UserRequests.AssignRole;
import com.rdev.hris.identity.api.user.UserRequests.Invite;
import com.rdev.hris.identity.api.user.UserRequests.Update;
import com.rdev.hris.identity.api.web.CreatedResponse;
import com.rdev.hris.identity.api.web.Versions;
import com.rdev.hris.identity.application.session.SessionService;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.shared.PageRequest;
import com.rdev.hris.identity.application.user.InvitationService;
import com.rdev.hris.identity.application.user.UserAdministrationService;
import com.rdev.hris.identity.application.user.UserDetailView;
import com.rdev.hris.identity.application.user.UserQueryService;
import com.rdev.hris.identity.application.user.UserSearch;
import com.rdev.hris.identity.application.user.UserStatusCounts;
import com.rdev.hris.identity.application.user.UserSummaryView;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import com.rdev.hris.identity.domain.user.UserStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
class UserController {

    private final UserQueryService queries;
    private final InvitationService invitations;
    private final UserAdministrationService administration;
    private final SessionService sessions;

    UserController(UserQueryService queries, InvitationService invitations, UserAdministrationService administration,
                   SessionService sessions) {
        this.queries = queries;
        this.invitations = invitations;
        this.administration = administration;
        this.sessions = sessions;
    }

    @GetMapping
    @RequiresPermission("identity.users.view")
    Page<UserSummaryView> list(@RequestParam(required = false) String search,
                               @RequestParam(required = false) UserStatus status,
                               @RequestParam(required = false) UUID roleId,
                               @RequestParam(defaultValue = "false") boolean lockedOut,
                               @RequestParam(defaultValue = "displayName") String sort,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {
        UserSort order = UserSort.parse(sort);
        return queries.search(new UserSearch(search, status, roleId, lockedOut, order.field(), order.descending(),
                new PageRequest(page, size)));
    }

    @GetMapping("/status-counts")
    @RequiresPermission("identity.users.view")
    UserStatusCounts countByStatus() {
        return queries.countByStatus();
    }

    @GetMapping("/{id}")
    @RequiresPermission("identity.users.view")
    ResponseEntity<UserDetailView> get(@PathVariable UUID id) {
        return detail(id);
    }

    @PostMapping
    @RequiresPermission("identity.users.invite")
    ResponseEntity<CreatedResponse> invite(@Valid @RequestBody Invite body) {
        UUID id = invitations.invite(body.email(), body.displayName(), body.roleIds());
        return ResponseEntity.created(URI.create("/api/v1/users/" + id)).body(new CreatedResponse(id));
    }

    @PostMapping("/{id}/resend-invitation")
    @RequiresPermission("identity.users.invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resendInvitation(@PathVariable UUID id) {
        invitations.resend(id);
    }

    @PutMapping("/{id}")
    @RequiresPermission("identity.users.edit")
    ResponseEntity<UserDetailView> update(@PathVariable UUID id, @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
                                          @Valid @RequestBody Update body) {
        administration.updateDisplayName(id, body.displayName(), Versions.fromIfMatch(ifMatch));
        return detail(id);
    }

    @PostMapping("/{id}/deactivate")
    @RequiresPermission("identity.users.deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@PathVariable UUID id) {
        administration.deactivate(id);
    }

    @PostMapping("/{id}/reactivate")
    @RequiresPermission("identity.users.deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivate(@PathVariable UUID id) {
        administration.reactivate(id);
    }

    @PostMapping("/{id}/unlock")
    @RequiresPermission("identity.users.unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlock(@PathVariable UUID id) {
        administration.unlock(id);
    }

    @PostMapping("/{id}/role-assignments")
    @RequiresPermission("identity.role-assignments.manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void assignRole(@PathVariable UUID id, @Valid @RequestBody AssignRole body) {
        administration.assignRole(id, body.roleId());
    }

    @DeleteMapping("/{id}/role-assignments/{assignmentId}")
    @RequiresPermission("identity.role-assignments.manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeRoleAssignment(@PathVariable UUID id, @PathVariable UUID assignmentId) {
        administration.removeRoleAssignment(id, assignmentId);
    }

    @DeleteMapping("/{id}/sessions")
    @RequiresPermission("identity.sessions.revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeSessions(@PathVariable UUID id) {
        sessions.revokeAllOf(id);
    }

    private ResponseEntity<UserDetailView> detail(UUID id) {
        UserDetailView user = queries.get(id);
        return ResponseEntity.ok().eTag(Versions.toETag(user.version())).body(user);
    }
}
