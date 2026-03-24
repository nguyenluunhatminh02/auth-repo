package com.enterprise.auth.config;

import com.enterprise.auth.security.oauth2.CustomOAuth2UserService;
import com.enterprise.auth.security.oauth2.OAuth2AuthenticationFailureHandler;
import com.enterprise.auth.security.oauth2.OAuth2AuthenticationSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;

import java.util.ArrayList;
import java.util.List;

/**
 * OAuth2 Configuration for Google and Microsoft SSO.
 */
@Configuration
@RequiredArgsConstructor
public class OAuth2Config {

    private final OAuth2Properties oauth2Properties;

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository() {
        List<ClientRegistration> registrations = new ArrayList<>();
        
        // Google OAuth2
        if (oauth2Properties.getGoogle() != null && oauth2Properties.getGoogle().getClientId() != null
                && !oauth2Properties.getGoogle().getClientId().isBlank()) {
            registrations.add(googleClientRegistration());
        }
        
        // Microsoft OAuth2
        if (oauth2Properties.getMicrosoft() != null && oauth2Properties.getMicrosoft().getClientId() != null
                && !oauth2Properties.getMicrosoft().getClientId().isBlank()) {
            registrations.add(microsoftClientRegistration());
        }
        
        // Always return a valid repository - if no providers configured, create a placeholder
        // This prevents Spring Security OAuth2 auto-configuration from failing
        if (registrations.isEmpty()) {
            // Create a dummy/disabled registration that won't be used
            // This allows the application to start without OAuth2 configured
            ClientRegistration dummyRegistration = ClientRegistration.withRegistrationId("none")
                    .clientId("dummy")
                    .clientSecret("dummy")
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("{baseUrl}/oauth2/callback/{registrationId}")
                    .authorizationUri("https://example.com/oauth2/authorize")
                    .tokenUri("https://example.com/oauth2/token")
                    .userInfoUri("https://example.com/oauth2/userinfo")
                    .userNameAttributeName("id")
                    .clientName("None (OAuth2 Disabled)")
                    .build();
            registrations.add(dummyRegistration);
        }
        
        return new InMemoryClientRegistrationRepository(registrations);
    }

    private ClientRegistration googleClientRegistration() {
        return ClientRegistration.withRegistrationId("google")
                .clientId(oauth2Properties.getGoogle().getClientId())
                .clientSecret(oauth2Properties.getGoogle().getClientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/api/v1/auth/oauth2/callback/{registrationId}")
                .scope("openid", "profile", "email")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://www.googleapis.com/oauth2/v4/token")
                .userInfoUri("https://www.googleapis.com/oauth2/v3/userinfo")
                .userNameAttributeName(IdTokenClaimNames.SUB)
                .jwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                .clientName("Google")
                .build();
    }

    private ClientRegistration microsoftClientRegistration() {
        String tenantId = oauth2Properties.getMicrosoft().getTenantId() != null 
                ? oauth2Properties.getMicrosoft().getTenantId() 
                : "common";
        
        return ClientRegistration.withRegistrationId("microsoft")
                .clientId(oauth2Properties.getMicrosoft().getClientId())
                .clientSecret(oauth2Properties.getMicrosoft().getClientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/api/v1/auth/oauth2/callback/{registrationId}")
                .scope("openid", "profile", "email")
                .authorizationUri("https://login.microsoftonline.com/" + tenantId + "/oauth2/v2.0/authorize")
                .tokenUri("https://login.microsoftonline.com/" + tenantId + "/oauth2/v2.0/token")
                .userInfoUri("https://graph.microsoft.com/oidc/userinfo")
                .userNameAttributeName(IdTokenClaimNames.SUB)
                .jwkSetUri("https://login.microsoftonline.com/" + tenantId + "/discovery/v2.0/keys")
                .clientName("Microsoft")
                .build();
    }
}
