package com.rdev.hris.identity.application.port;

import java.util.function.Supplier;

/** Transaction boundary. An exception thrown by the work rolls everything back. */
public interface UnitOfWork {

    <T> T execute(Supplier<T> work);

    /** Runs the action once the current transaction has committed; never after a rollback. */
    void afterCommit(Runnable action);

    default void run(Runnable work) {
        execute(() -> {
            work.run();
            return null;
        });
    }
}
