package com.rdev.hris.identity.api.audit;

import com.rdev.hris.identity.application.audit.AuditEntryView;
import com.rdev.hris.identity.application.audit.AuditOutcome;
import com.rdev.hris.identity.application.audit.AuditSearch;
import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.application.shared.Page;
import com.rdev.hris.identity.application.shared.PageRequest;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
class AuditLogController {

    private final AuditService audit;

    AuditLogController(AuditService audit) {
        this.audit = audit;
    }

    /** "from" is inclusive and "to" exclusive, e.g. 2027-01-31T00:00:00Z. */
    @GetMapping("/api/v1/audit-logs")
    @RequiresPermission("identity.audit.view")
    Page<AuditEntryView> list(@RequestParam(required = false) UUID actorId,
                            @RequestParam(required = false) UUID subjectId,
                            @RequestParam(required = false) String action,
                            @RequestParam(required = false) AuditOutcome outcome,
                            @RequestParam(required = false) Instant from,
                            @RequestParam(required = false) Instant to,
                            @RequestParam(required = false) String search,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {
        return audit.search(new AuditSearch(actorId, subjectId, action, outcome, from, to, search,
                new PageRequest(page, size)));
    }
}
