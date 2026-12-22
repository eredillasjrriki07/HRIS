package com.rdev.hris.identity.api.role;

import com.rdev.hris.identity.api.role.RoleRequests.Create;
import com.rdev.hris.identity.api.role.RoleRequests.ReplacePermissions;
import com.rdev.hris.identity.api.role.RoleRequests.Update;
import com.rdev.hris.identity.api.web.CreatedResponse;
import com.rdev.hris.identity.api.web.Versions;
import com.rdev.hris.identity.application.role.RoleService;
import com.rdev.hris.identity.application.role.RoleView;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/roles")
class RoleController {

    private final RoleService roles;

    RoleController(RoleService roles) {
        this.roles = roles;
    }

    @GetMapping
    @RequiresPermission("identity.roles.view")
    List<RoleView> list() {
        return roles.list();
    }

    @GetMapping("/{id}")
    @RequiresPermission("identity.roles.view")
    ResponseEntity<RoleView> get(@PathVariable UUID id) {
        return detail(id);
    }

    @PostMapping
    @RequiresPermission("identity.roles.manage")
    ResponseEntity<CreatedResponse> create(@Valid @RequestBody Create body) {
        UUID id = roles.create(body.name(), body.description(), body.permissions());
        return ResponseEntity.created(URI.create("/api/v1/roles/" + id)).body(new CreatedResponse(id));
    }

    @PutMapping("/{id}")
    @RequiresPermission("identity.roles.manage")
    ResponseEntity<RoleView> update(@PathVariable UUID id, @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
                                    @Valid @RequestBody Update body) {
        roles.update(id, body.name(), body.description(), Versions.fromIfMatch(ifMatch));
        return detail(id);
    }

    @PutMapping("/{id}/permissions")
    @RequiresPermission("identity.roles.manage")
    ResponseEntity<RoleView> replacePermissions(@PathVariable UUID id,
                                                @RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
                                                @Valid @RequestBody ReplacePermissions body) {
        roles.replacePermissions(id, body.permissions(), Versions.fromIfMatch(ifMatch));
        return detail(id);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("identity.roles.manage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        roles.delete(id);
    }

    private ResponseEntity<RoleView> detail(UUID id) {
        RoleView role = roles.get(id);
        return ResponseEntity.ok().eTag(Versions.toETag(role.version())).body(role);
    }
}
