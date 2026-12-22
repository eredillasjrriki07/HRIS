package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.application.port.UnitOfWork;
import com.rdev.hris.identity.application.shared.ApplicationErrors;
import com.rdev.hris.identity.domain.exception.IdentityErrors;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

@Component
class SpringUnitOfWork implements UnitOfWork {

    private final TransactionTemplate transactions;

    SpringUnitOfWork(PlatformTransactionManager transactionManager) {
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        try {
            return transactions.execute(_ -> work.get());
        } catch (ConcurrencyFailureException e) {
            throw ApplicationErrors.concurrencyConflict();
        } catch (DataIntegrityViolationException e) {
            throw translate(e);
        }
    }

    @Override
    public void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /** Two requests can both pass an "is it free?" check; the database constraint then decides. */
    private static RuntimeException translate(DataIntegrityViolationException e) {
        String constraint = null;
        for (Throwable t = e; t != null && constraint == null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException violation) {
                constraint = violation.getConstraintName();
            }
        }
        return switch (constraint) {
            case "uq_identity_user_email" -> IdentityErrors.emailTaken();
            case "uq_identity_role_name" -> IdentityErrors.roleNameTaken();
            case "uq_identity_assignment" -> IdentityErrors.duplicateAssignment();
            // The role was deleted while being assigned, or assigned while being deleted.
            case "fk_identity_assignment_role" -> ApplicationErrors.concurrencyConflict();
            case null, default -> e;
        };
    }
}
