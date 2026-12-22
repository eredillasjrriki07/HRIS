package com.rdev.hris.identity.application.port;

@FunctionalInterface
public interface RequestContextProvider {

    RequestContext current();
}
