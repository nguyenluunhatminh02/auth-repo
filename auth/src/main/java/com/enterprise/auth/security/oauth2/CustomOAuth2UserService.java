package com.enterprise.auth.security.oauth2;

import com.enterprise.auth.entity.OAuthAccount;
import com.enterprise.auth.entity.Role;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.repository.OAuthAccountRepository;
import com.enterprise.auth.repository.RoleRepository;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Custom OAuth2 User Service for processing OAuth2 logins.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final OAuthAccountRepository oAuthAccountRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        
        return processOAuth2User(userRequest, oAuth2User);
    }

    private OAuth2User processOAuth2User(OAuth2UserRequest userRequest, OAuth2User oAuth2User) {
        String provider = userRequest.getClientRegistration().getRegistrationId();
        Map<String, Object> attributes = oAuth2User.getAttributes();
        
        OAuth2UserInfo userInfo = OAuth2UserInfoFactory.getOAuth2UserInfo(provider, attributes);
        
        if (userInfo.getEmail() == null || userInfo.getEmail().isEmpty()) {
            throw new OAuth2AuthenticationException("Email not found from OAuth2 provider");
        }

        String email = userInfo.getEmail().toLowerCase();
        String providerId = userInfo.getId();
        
        // Check if OAuth account exists
        Optional<OAuthAccount> existingOAuthAccount = oAuthAccountRepository
                .findByProviderAndProviderUserId(provider, providerId);
        
        User user;
        if (existingOAuthAccount.isPresent()) {
            // Existing OAuth account - get the user
            OAuthAccount oauthAccount = existingOAuthAccount.get();
            user = oauthAccount.getUser();
            if (user == null) {
                throw new OAuth2AuthenticationException("User not found for OAuth account");
            }
            
            // Update OAuth account info
            updateOAuthAccount(oauthAccount, userInfo);
            
        } else {
            // Check if user exists with this email
            Optional<User> existingUser = userRepository.findByEmail(email);
            
            if (existingUser.isPresent()) {
                // Link OAuth account to existing user
                user = existingUser.get();
                createOAuthAccount(user, provider, providerId, userInfo);
                
                auditLogService.log(user.getId(), "OAUTH_LINKED", 
                        "OAuth account linked: " + provider, null);
            } else {
                // Create new user from OAuth
                user = createUserFromOAuth(userInfo, provider, providerId);
                
                auditLogService.log(user.getId(), "USER_REGISTERED_OAUTH", 
                        "User registered via OAuth: " + provider, null);
            }
        }
        
        // Update last login
        user.updateLastLogin();
        userRepository.save(user);
        
        log.info("OAuth2 login successful for user: {} via {}", email, provider);
        
        return new CustomOAuth2User(user, attributes, userInfo.getNameAttributeKey());
    }

    private User createUserFromOAuth(OAuth2UserInfo userInfo, String provider, String providerId) {
        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new RuntimeException("Default role not found"));
        
        User user = User.builder()
                .email(userInfo.getEmail().toLowerCase())
                .firstName(userInfo.getFirstName())
                .lastName(userInfo.getLastName())
                .profilePicture(userInfo.getImageUrl())
                .roles(new HashSet<>(Set.of(userRole)))
                .enabled(true)
                .emailVerified(true) // Email verified by OAuth provider
                .accountLocked(false)
                .mfaEnabled(false)
                .build();
        
        user = userRepository.save(user);
        
        createOAuthAccount(user, provider, providerId, userInfo);
        
        return user;
    }

    private void createOAuthAccount(User user, String provider, String providerId, OAuth2UserInfo userInfo) {
        OAuthAccount oAuthAccount = OAuthAccount.builder()
                .user(user)
                .provider(provider)
                .providerUserId(providerId)
                .email(userInfo.getEmail())
                .name(userInfo.getName())
                .imageUrl(userInfo.getImageUrl())
                .build();
        
        oAuthAccountRepository.save(oAuthAccount);
    }

    private void updateOAuthAccount(OAuthAccount oAuthAccount, OAuth2UserInfo userInfo) {
        oAuthAccount.setName(userInfo.getName());
        oAuthAccount.setImageUrl(userInfo.getImageUrl());
        oAuthAccountRepository.save(oAuthAccount);
    }
}
