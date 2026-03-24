package com.enterprise.auth.security.oauth2;

import java.util.Map;

/**
 * Factory for creating OAuth2UserInfo based on provider.
 */
public class OAuth2UserInfoFactory {

    public static OAuth2UserInfo getOAuth2UserInfo(String registrationId, Map<String, Object> attributes) {
        if ("google".equalsIgnoreCase(registrationId)) {
            return new GoogleOAuth2UserInfo(attributes);
        } else if ("microsoft".equalsIgnoreCase(registrationId)) {
            return new MicrosoftOAuth2UserInfo(attributes);
        } else {
            throw new IllegalArgumentException("OAuth2 provider not supported: " + registrationId);
        }
    }
}
