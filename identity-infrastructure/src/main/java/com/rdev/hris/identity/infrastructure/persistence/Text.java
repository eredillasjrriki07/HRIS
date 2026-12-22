package com.rdev.hris.identity.infrastructure.persistence;

import java.util.Locale;

final class Text {

    private Text() {
    }

    /** Request headers are caller-controlled and must not be able to overflow a column. */
    static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    /** A pattern for "like ... escape '!'" that finds the text anywhere in a lower-case column. */
    static String containsPattern(String text) {
        return "%" + text.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
