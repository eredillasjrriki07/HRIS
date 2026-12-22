package com.rdev.hris.identity.api.config;

import com.rdev.hris.identity.api.security.EndpointAccess;
import com.rdev.hris.identity.api.security.EndpointAuthorizationManager;
import com.rdev.hris.identity.api.web.CorrelationIdFilter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import jakarta.servlet.DispatcherType;
import java.time.Duration;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityWebProperties.class)
class SecurityConfiguration {

    /**
     * Protects the API of every HRIS module.
     *
     * <p>Why Spring's CSRF tokens are off: CSRF abuses credentials that browsers attach by themselves. The API is
     * authenticated by the Authorization header, which browsers never attach by themselves. The one exception is the
     * refresh cookie, which is SameSite=Strict, only sent to /api/v1/auth, and only accepted together with an Origin
     * header (see AuthController). The CORS filter rejects every Origin that is neither the API's own nor in the
     * allow-list, before any controller runs.
     */
    @Bean
    @Order(100)
    SecurityFilterChain apiSecurity(HttpSecurity http, EndpointAuthorizationManager endpointAuthorization,
                                    EndpointAccess endpointAccess,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        // Both answer through ApiExceptionHandler, so that all errors have the same format.
        AuthenticationEntryPoint unauthenticated = (request, response, e) -> errors.resolveException(request, response, null, e);
        AccessDeniedHandler denied = (request, response, e) -> errors.resolveException(request, response, null, e);

        DefaultBearerTokenResolver defaultResolver = new DefaultBearerTokenResolver();
        // An expired access token in the header must not prevent a client from refreshing or signing in.
        BearerTokenResolver tokenResolver =
                request -> endpointAccess.isPublic(request) ? null : defaultResolver.resolve(request);

        return http.securityMatcher("/api/**")
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthenticated).accessDeniedHandler(denied))
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults())
                        .bearerTokenResolver(tokenResolver)
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(denied))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().access(endpointAuthorization))
                .build();
    }

    /** Everything outside /api is closed, unless the application adds an earlier filter chain (e.g. for Actuator). */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE - 10)
    SecurityFilterChain denyEverythingElse(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(IdentityWebProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.IF_MATCH,
                CorrelationIdFilter.HEADER));
        cors.setExposedHeaders(List.of(HttpHeaders.ETAG, HttpHeaders.LOCATION, HttpHeaders.RETRY_AFTER,
                CorrelationIdFilter.HEADER));
        cors.setAllowCredentials(true);
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
