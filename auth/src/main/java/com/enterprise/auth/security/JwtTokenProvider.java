package com.enterprise.auth.security;

import com.enterprise.auth.config.properties.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * JWT Token Provider for generating and validating JWT tokens.
 * Supports both symmetric (HMAC) and asymmetric (RSA) signing.
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final boolean useAsymmetricKeys;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        
        // Check if asymmetric keys are configured
        if (jwtProperties.getPrivateKey() != null && !jwtProperties.getPrivateKey().isEmpty()
                && jwtProperties.getPublicKey() != null && !jwtProperties.getPublicKey().isEmpty()) {
            this.useAsymmetricKeys = true;
            this.privateKey = loadPrivateKey(jwtProperties.getPrivateKey());
            this.publicKey = loadPublicKey(jwtProperties.getPublicKey());
            this.secretKey = null;
            log.info("JWT configured with RSA asymmetric keys");
        } else {
            this.useAsymmetricKeys = false;
            this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.getSecret()));
            this.privateKey = null;
            this.publicKey = null;
            log.info("JWT configured with HMAC symmetric key");
        }
    }

    /**
     * Generate access token for authenticated user.
     *
     * @param authentication the authentication object
     * @param deviceId the device identifier
     * @return JWT access token
     */
    public String generateAccessToken(Authentication authentication, String deviceId) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        return generateAccessToken(userPrincipal, deviceId);
    }

    /**
     * Generate access token for user principal.
     *
     * @param userPrincipal the user principal
     * @param deviceId the device identifier
     * @return JWT access token
     */
    public String generateAccessToken(UserPrincipal userPrincipal, String deviceId) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(jwtProperties.getAccessTokenExpirationMs());

        Map<String, Object> claims = new HashMap<>();
        claims.put("email", userPrincipal.getEmail());
        claims.put("roles", userPrincipal.getRoleNames());
        claims.put("authorities", userPrincipal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList()));
        claims.put("deviceId", deviceId);
        claims.put("type", "ACCESS");

        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userPrincipal.getId().toString())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claims(claims);

        if (useAsymmetricKeys) {
            builder.signWith(privateKey, Jwts.SIG.RS256);
        } else {
            builder.signWith(secretKey, Jwts.SIG.HS512);
        }

        return builder.compact();
    }

    /**
     * Generate refresh token for user.
     *
     * @param userPrincipal the user principal
     * @param deviceId the device identifier
     * @return JWT refresh token
     */
    public String generateRefreshToken(UserPrincipal userPrincipal, String deviceId) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(jwtProperties.getRefreshTokenExpirationMs());

        Map<String, Object> claims = new HashMap<>();
        claims.put("deviceId", deviceId);
        claims.put("type", "REFRESH");

        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userPrincipal.getId().toString())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claims(claims);

        if (useAsymmetricKeys) {
            builder.signWith(privateKey, Jwts.SIG.RS256);
        } else {
            builder.signWith(secretKey, Jwts.SIG.HS512);
        }

        return builder.compact();
    }

    /**
     * Generate MFA token (short-lived token for MFA verification step).
     *
     * @param userId the user ID
     * @return JWT MFA token
     */
    public String generateMfaToken(UUID userId) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(300); // 5 minutes for MFA verification

        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "MFA_PENDING");

        JwtBuilder builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claims(claims);

        if (useAsymmetricKeys) {
            builder.signWith(privateKey, Jwts.SIG.RS256);
        } else {
            builder.signWith(secretKey, Jwts.SIG.HS512);
        }

        return builder.compact();
    }

    /**
     * Get user ID from JWT token.
     *
     * @param token the JWT token
     * @return user ID
     */
    public UUID getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        return UUID.fromString(claims.getSubject());
    }

    /**
     * Get device ID from JWT token.
     *
     * @param token the JWT token
     * @return device ID
     */
    public String getDeviceIdFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.get("deviceId", String.class);
    }

    /**
     * Get token type from JWT token.
     *
     * @param token the JWT token
     * @return token type (ACCESS, REFRESH, MFA_PENDING)
     */
    public String getTokenType(String token) {
        Claims claims = parseToken(token);
        return claims.get("type", String.class);
    }

    /**
     * Get token ID (jti) from JWT token.
     *
     * @param token the JWT token
     * @return token ID
     */
    public String getTokenId(String token) {
        Claims claims = parseToken(token);
        return claims.getId();
    }

    /**
     * Get token expiration date.
     *
     * @param token the JWT token
     * @return expiration date
     */
    public Date getExpirationFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.getExpiration();
    }

    /**
     * Validate JWT token.
     *
     * @param token the JWT token
     * @return true if valid, false otherwise
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (SignatureException e) {
            log.error("Invalid JWT signature: {}", e.getMessage());
        } catch (MalformedJwtException e) {
            log.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    /**
     * Validate token and check if it's an access token.
     *
     * @param token the JWT token
     * @return true if valid access token
     */
    public boolean validateAccessToken(String token) {
        try {
            Claims claims = parseToken(token);
            String type = claims.get("type", String.class);
            return "ACCESS".equals(type);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Validate token and check if it's a refresh token.
     *
     * @param token the JWT token
     * @return true if valid refresh token
     */
    public boolean validateRefreshToken(String token) {
        try {
            Claims claims = parseToken(token);
            String type = claims.get("type", String.class);
            return "REFRESH".equals(type);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Get remaining time to expiration in milliseconds.
     *
     * @param token the JWT token
     * @return remaining time in milliseconds
     */
    public long getRemainingTimeMillis(String token) {
        Date expiration = getExpirationFromToken(token);
        return expiration.getTime() - System.currentTimeMillis();
    }

    /**
     * Parse JWT token and return claims.
     */
    private Claims parseToken(String token) {
        JwtParser parser;
        if (useAsymmetricKeys) {
            parser = Jwts.parser()
                    .verifyWith(publicKey)
                    .build();
        } else {
            parser = Jwts.parser()
                    .verifyWith(secretKey)
                    .build();
        }
        return parser.parseSignedClaims(token).getPayload();
    }

    /**
     * Load RSA private key from PEM format.
     */
    private PrivateKey loadPrivateKey(String privateKeyPem) {
        try {
            String key = privateKeyPem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            
            byte[] keyBytes = Decoders.BASE64.decode(key);
            PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
            KeyFactory factory = KeyFactory.getInstance("RSA");
            return factory.generatePrivate(spec);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load private key", e);
        }
    }

    /**
     * Load RSA public key from PEM format.
     */
    private PublicKey loadPublicKey(String publicKeyPem) {
        try {
            String key = publicKeyPem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            
            byte[] keyBytes = Decoders.BASE64.decode(key);
            X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
            KeyFactory factory = KeyFactory.getInstance("RSA");
            return factory.generatePublic(spec);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load public key", e);
        }
    }

    /**
     * Get access token expiration duration in milliseconds.
     */
    public long getAccessTokenExpirationMs() {
        return jwtProperties.getAccessTokenExpirationMs();
    }

    /**
     * Get refresh token expiration duration in milliseconds.
     */
    public long getRefreshTokenExpirationMs() {
        return jwtProperties.getRefreshTokenExpirationMs();
    }
}
