package com.rdev.hris.identity.api.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Settings under "hris.identity.web".
 *
 * @param allowedOrigins browser origins that may call the API from another host, e.g. https://hris.example.com
 */
@Validated
@ConfigurationProperties("hris.identity.web")
public record IdentityWebProperties(@DefaultValue List<String> allowedOrigins, @DefaultValue RateLimits rateLimits) {

    public IdentityWebProperties {
        if (allowedOrigins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalArgumentException("hris.identity.web.allowed-origins must not contain wildcards");
        }
    }

    public record RateLimits(@DefaultValue("10") @Min(1) int loginPerMinute,
                             @DefaultValue("30") @Min(1) int refreshPerMinute,
                             @DefaultValue("3") @Min(1) int forgotPasswordPerHour) {
    }
}
