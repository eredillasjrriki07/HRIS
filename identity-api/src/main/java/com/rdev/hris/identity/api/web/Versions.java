package com.rdev.hris.identity.api.web;

import com.rdev.hris.identity.domain.exception.DomainErrorKind;
import com.rdev.hris.identity.domain.exception.DomainException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts between the concurrency version of a record and its ETag, e.g. 3 and "3". */
public final class Versions {

    // Proxies that compress responses may turn "3" into W/"3".
    private static final Pattern ETAG = Pattern.compile("(?:W/)?\"(\\d{1,18})\"");

    private Versions() {
    }

    public static String toETag(long version) {
        return "\"" + version + "\"";
    }

    public static long fromIfMatch(String header) {
        Matcher matcher = ETAG.matcher(header.trim());
        if (!matcher.matches()) {
            throw new DomainException("request.invalid_if_match",
                    "If-Match must contain the ETag returned when the record was read.", DomainErrorKind.VALIDATION);
        }
        return Long.parseLong(matcher.group(1));
    }
}
