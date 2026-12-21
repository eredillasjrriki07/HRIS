package com.rdev.hris.identity.domain.user;

/**
 * Port-like abstraction; the infrastructure supplies the actual common-password list.
 */
@FunctionalInterface
public interface CommonPasswords {
    /**
     * @param lowerCasePassword the candidate, already lower-cased
     */
    boolean contains(String lowerCasePassword);
}