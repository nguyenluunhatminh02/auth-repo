package com.enterprise.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * OAuth2 configuration properties.
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "oauth2")
public class OAuth2Properties {

    private GoogleProvider google;
    private MicrosoftProvider microsoft;

    @Data
    public static class GoogleProvider {
        private String clientId;
        private String clientSecret;
    }

    @Data
    public static class MicrosoftProvider {
        private String clientId;
        private String clientSecret;
        private String tenantId;
    }
}
