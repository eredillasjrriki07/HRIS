package com.rdev.hris.identity.contracts.access;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Only users holding the permission may call the endpoint. Every endpoint needs exactly one access annotation. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

    /** A declared permission code, e.g. "identity.users.view". */
    String value();
}
