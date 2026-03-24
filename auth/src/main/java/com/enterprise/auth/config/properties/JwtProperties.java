package com.enterprise.auth.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {
    private AccessToken accessToken = new AccessToken();
    private RefreshToken refreshToken = new RefreshToken();
    private String issuer = "auth-service";
    private String privateKey;
    private String publicKey;
    private String secret; // For development with symmetric key

    // Convenience getters returning milliseconds
    public long getAccessTokenExpirationMs() {
        return accessToken.getExpiration();
    }

    public long getRefreshTokenExpirationMs() {
        return refreshToken.getExpiration();
    }

    @Data
    public static class AccessToken {
        private long expiration = 900000; // 15 minutes
    }

    @Data
    public static class RefreshToken {
        private long expiration = 604800000; // 7 days
    }
}
