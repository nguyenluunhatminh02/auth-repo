package com.enterprise.auth.security.oauth2;

import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.DeviceService;
import com.enterprise.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.UUID;

/**
 * OAuth2 Authentication Success Handler.
 * Generates JWT tokens and redirects to frontend with tokens.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenService tokenService;
    private final DeviceService deviceService;

    @Value("${app.oauth2.redirect-uri:http://localhost:3000/oauth2/redirect}")
    private String redirectUri;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                         Authentication authentication) throws IOException {
        
        CustomOAuth2User oAuth2User = (CustomOAuth2User) authentication.getPrincipal();
        UserPrincipal userPrincipal = oAuth2User.getUserPrincipal();
        
        // Generate device ID for OAuth login
        String deviceId = UUID.randomUUID().toString();
        
        // Register device
        deviceService.registerDevice(
                userPrincipal.getId(),
                deviceId,
                "OAuth Login",
                "WEB",
                request
        );
        
        // Generate tokens
        String accessToken = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);
        String refreshToken = jwtTokenProvider.generateRefreshToken(userPrincipal, deviceId);
        
        // Store refresh token
        tokenService.storeRefreshToken(userPrincipal.getId(), deviceId, refreshToken);
        
        // Build redirect URL with tokens
        String targetUrl = UriComponentsBuilder.fromUriString(redirectUri)
                .queryParam("access_token", accessToken)
                .queryParam("refresh_token", refreshToken)
                .queryParam("token_type", "Bearer")
                .queryParam("expires_in", jwtTokenProvider.getAccessTokenExpirationMs() / 1000)
                .build().toUriString();
        
        log.info("OAuth2 login successful for user: {}", userPrincipal.getEmail());
        
        getRedirectStrategy().sendRedirect(request, response, targetUrl);
    }
}
