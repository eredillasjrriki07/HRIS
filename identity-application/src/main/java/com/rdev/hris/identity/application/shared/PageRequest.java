package com.rdev.hris.identity.application.shared;

/** Zero-based page. */
public record PageRequest(int page, int size) {

    public static final int MAX_SIZE = 100;

    public PageRequest {
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw ApplicationErrors.invalidPage(MAX_SIZE);
        }
    }
}
