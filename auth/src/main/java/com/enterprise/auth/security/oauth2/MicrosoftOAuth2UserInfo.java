package com.enterprise.auth.security.oauth2;

import java.util.Map;

/**
 * Microsoft OAuth2 user info.
 */
public class MicrosoftOAuth2UserInfo extends OAuth2UserInfo {

    public MicrosoftOAuth2UserInfo(Map<String, Object> attributes) {
        super(attributes);
    }

    @Override
    public String getId() {
        return (String) attributes.get("sub");
    }

    @Override
    public String getName() {
        return (String) attributes.get("name");
    }

    @Override
    public String getEmail() {
        // Microsoft may return email in different fields
        String email = (String) attributes.get("email");
        if (email == null) {
            email = (String) attributes.get("preferred_username");
        }
        return email;
    }

    @Override
    public String getImageUrl() {
        // Microsoft Graph API requires separate call for profile picture
        return null;
    }

    @Override
    public String getFirstName() {
        return (String) attributes.get("given_name");
    }

    @Override
    public String getLastName() {
        return (String) attributes.get("family_name");
    }

    @Override
    public String getNameAttributeKey() {
        return "sub";
    }
}
