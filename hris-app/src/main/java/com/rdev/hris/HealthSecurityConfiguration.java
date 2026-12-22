package com.rdev.hris;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Lets load balancers and orchestrators ask for the health status (up or down, no details) without signing in. */
@Configuration(proxyBeanMethods = false)
class HealthSecurityConfiguration {

    @Bean
    @Order(50)
    SecurityFilterChain healthSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/actuator/health/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET).permitAll()
                        .anyRequest().denyAll())
                .build();
    }
}
