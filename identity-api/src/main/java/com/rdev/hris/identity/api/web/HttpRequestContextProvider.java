package com.rdev.hris.identity.api.web;

import com.rdev.hris.identity.application.port.RequestContext;
import com.rdev.hris.identity.application.port.RequestContextProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Behind a proxy, set server.forward-headers-strategy; otherwise every request has the proxy's IP address. */
@Component
class HttpRequestContextProvider implements RequestContextProvider {

    @Override
    public RequestContext current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return RequestContext.NONE;
        }
        HttpServletRequest request = attributes.getRequest();
        return new RequestContext(request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT),
                CorrelationIdFilter.current());
    }
}
