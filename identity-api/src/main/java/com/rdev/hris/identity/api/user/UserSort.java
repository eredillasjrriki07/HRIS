package com.rdev.hris.identity.api.user;

import com.rdev.hris.identity.application.user.UserSortField;
import com.rdev.hris.identity.domain.exception.DomainErrorKind;
import com.rdev.hris.identity.domain.exception.DomainException;

import java.util.Map;

/** Parses "displayName" or "displayName,desc". Only listed fields are accepted. */
record UserSort(UserSortField field, boolean descending) {

    private static final Map<String, UserSortField> FIELDS = Map.of(
            "email", UserSortField.EMAIL,
            "displayName", UserSortField.DISPLAY_NAME,
            "status", UserSortField.STATUS,
            "lastLoginAt", UserSortField.LAST_LOGIN_AT,
            "createdAt", UserSortField.CREATED_AT);

    static UserSort parse(String value) {
        String[] parts = value.split(",", -1);
        UserSortField field = FIELDS.get(parts[0]);
        boolean validDirection = parts.length == 1
                || parts.length == 2 && (parts[1].equals("asc") || parts[1].equals("desc"));
        if (field == null || !validDirection) {
            throw new DomainException("request.invalid_sort",
                    "Sort must be one of email, displayName, status, lastLoginAt or createdAt, optionally followed by "
                            + "\",asc\" or \",desc\".", DomainErrorKind.VALIDATION);
        }
        return new UserSort(field, parts.length == 2 && parts[1].equals("desc"));
    }
}
