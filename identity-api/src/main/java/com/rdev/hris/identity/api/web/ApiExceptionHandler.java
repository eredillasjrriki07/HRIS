package com.rdev.hris.identity.api.web;

import com.rdev.hris.identity.api.security.EndpointAuthorizationManager.Decision;
import com.rdev.hris.identity.application.audit.AuditService;
import com.rdev.hris.identity.domain.exception.DomainErrorKind;
import com.rdev.hris.identity.domain.exception.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every error is an RFC 9457 problem with a stable "code" and the "traceId" of the request. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    record FieldError(String field, String message) {
    }

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final AuditService audit;

    ApiExceptionHandler(AuditService audit) {
        this.audit = audit;
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onDomainError(DomainException e, HttpServletRequest request) {
        if (e.kind() == DomainErrorKind.FORBIDDEN) {
            audit.recordAccessDenied(resource(request), e.details()); // e.details() must not reach the caller
        }
        HttpStatus status = switch (e.kind()) {
            case VALIDATION -> HttpStatus.BAD_REQUEST;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
        };
        return problem(status, e.code(), e.getMessage()).build();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onUnauthenticated(AuthenticationException e) {
        return problem(HttpStatus.UNAUTHORIZED, "auth.unauthenticated", "Authentication is required.")
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer").build();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onAccessDenied(AccessDeniedException e, HttpServletRequest request) {
        Decision decision = e instanceof AuthorizationDeniedException denied
                && denied.getAuthorizationResult() instanceof Decision d ? d : null;
        if (decision != null && decision.passwordChangeRequired()) {
            audit.recordAccessDenied(resource(request), Map.of("reason", "password_change_required"));
            return problem(HttpStatus.FORBIDDEN, "auth.password_change_required",
                    "You must change your password first.").build();
        }
        audit.recordAccessDenied(resource(request), decision == null || decision.requiredPermission() == null
                ? Map.of() : Map.of("requiredPermission", decision.requiredPermission()));
        return problem(HttpStatus.FORBIDDEN, "auth.forbidden", "You are not allowed to do this.").build();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onRateLimit(RateLimitExceededException e) {
        return problem(HttpStatus.TOO_MANY_REQUESTS, "request.rate_limited", "Too many requests. Try again later.")
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.retryAfterSeconds())).build();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> onUnexpected(Exception e) {
        log.error("Unexpected error", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error", "An unexpected error occurred.").build();
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage())).toList();
        ProblemDetail body = body(status, "request.validation_failed", "One or more fields are invalid.");
        body.setProperty("errors", errors);
        return handleExceptionInternal(e, body, headers, status, request);
    }

    /** All other errors that Spring MVC itself detects: malformed JSON, wrong parameter types, unknown paths, ... */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = body instanceof ProblemDetail p ? p : ProblemDetail.forStatus(status);
        if (problem.getProperties() == null || !problem.getProperties().containsKey("code")) {
            HttpStatus known = HttpStatus.resolve(status.value());
            String name = known == null ? "error" : known.name().toLowerCase(Locale.ROOT);
            problem.setProperty("code", "request." + name);
            problem.setProperty("traceId", CorrelationIdFilter.current());
        }
        return super.handleExceptionInternal(e, problem, headers, status, request);
    }

    private static ProblemBuilder problem(HttpStatus status, String code, String detail) {
        return new ProblemBuilder(body(status, code, detail), new HttpHeaders());
    }

    private static ProblemDetail body(HttpStatusCode status, String code, String detail) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        body.setProperty("traceId", CorrelationIdFilter.current());
        return body;
    }

    private record ProblemBuilder(ProblemDetail body, HttpHeaders headers) {

        ProblemBuilder header(String name, String value) {
            headers.set(name, value);
            return this;
        }

        ResponseEntity<ProblemDetail> build() {
            return ResponseEntity.status(body.getStatus()).headers(headers).body(body);
        }
    }

    private static String resource(HttpServletRequest request) {
        return request.getMethod() + " " + request.getRequestURI();
    }
}
