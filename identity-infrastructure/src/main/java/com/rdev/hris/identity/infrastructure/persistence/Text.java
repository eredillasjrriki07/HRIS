package com.rdev.hris.identity.infrastructure.persistence;

/** Request headers are caller-controlled and must not be able to overflow a column. */
final class Text {

    private Text() {
    }

    static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
