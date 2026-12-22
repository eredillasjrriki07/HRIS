package com.rdev.hris.identity.application.port;

/** Any value may be null outside an HTTP request. */
public record RequestContext(String ipAddress, String userAgent, String correlationId) {

    public static final RequestContext NONE = new RequestContext(null, null, null);
}
