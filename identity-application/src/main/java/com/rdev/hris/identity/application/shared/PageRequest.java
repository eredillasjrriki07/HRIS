package com.rdev.hris.identity.application.shared;

/** Zero-based page. */
public record PageRequest(int page, int size) {

    public static final int MAX_SIZE = 100;
    private static final int MAX_PAGE = 1_000_000;

    public PageRequest {
        if (page < 0 || page > MAX_PAGE || size < 1 || size > MAX_SIZE) {
            throw ApplicationErrors.invalidPage(MAX_PAGE, MAX_SIZE);
        }
    }
}
