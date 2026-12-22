package com.rdev.hris;

import com.rdev.hris.identity.contracts.access.PublicEndpoint;
import com.rdev.hris.identity.contracts.access.RequiresPermission;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/** The API reference page at /scalar. Only exists where scalar.enabled is true, which is the local profile. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "scalar.enabled", havingValue = "true")
class ApiDocumentationConfiguration {

    private static final String ACCESS_TOKEN = "accessToken";

    /** Passwords and tokens are typed into this page, so the browser may only let it talk to this application. */
    private static final String ONLY_THIS_APPLICATION = "default-src 'self'; script-src 'self' 'unsafe-inline'; "
            + "style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'; "
            + "form-action 'self'; base-uri 'self'";

    @Bean
    @Order(60)
    SecurityFilterChain apiDocumentationSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/scalar/**", "/v3/api-docs/**")
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(ONLY_THIS_APPLICATION)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET).permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("HRIS API").version("v1").description("""
                        1. Send `POST /api/v1/auth/login` with `"tokenTransport": "BODY"`.
                        2. Paste the `accessToken` from the answer into the authentication field.

                        After the first sign-in, change the password and then call `/api/v1/auth/refresh` for a new token."""))
                .components(new Components().addSecuritySchemes(ACCESS_TOKEN,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(ACCESS_TOKEN));
    }

    /** Shows who may call each endpoint, taken from the same annotations that enforce it. */
    @Bean
    OperationCustomizer accessRules() {
        return (operation, method) -> {
            RequiresPermission required = method.getMethodAnnotation(RequiresPermission.class);
            if (method.hasMethodAnnotation(PublicEndpoint.class)) {
                operation.setSecurity(List.of());
                operation.setDescription("No sign-in needed.");
            } else {
                operation.setDescription(required == null ? "For every signed-in user."
                        : "Needs the permission `" + required.value() + "`.");
            }
            if (operation.getParameters() != null) {
                // Browsers fill these in themselves and do not let a page set them.
                operation.getParameters().removeIf(p -> "cookie".equals(p.getIn()) || "Origin".equals(p.getName()));
            }
            return operation;
        };
    }
}
