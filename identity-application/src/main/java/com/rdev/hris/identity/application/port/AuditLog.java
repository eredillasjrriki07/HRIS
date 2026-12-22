package com.rdev.hris.identity.application.port;

import com.rdev.hris.identity.application.audit.AuditEntry;
import com.rdev.hris.identity.application.audit.AuditSearch;
import com.rdev.hris.identity.application.shared.Page;

/** Append-only: there is deliberately no update or delete. */
public interface AuditLog {

    void append(AuditEntry entry);

    /** Newest first. */
    Page<AuditEntry> search(AuditSearch search);
}
