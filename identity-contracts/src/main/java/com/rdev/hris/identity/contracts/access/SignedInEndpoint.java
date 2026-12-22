package com.rdev.hris.identity.contracts.access;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Any signed-in user may call the endpoint. Every endpoint needs exactly one access annotation. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface SignedInEndpoint {

    /** Whether it stays available while the user is still required to change their password. */
    boolean allowedDuringPasswordChange() default false;
}
