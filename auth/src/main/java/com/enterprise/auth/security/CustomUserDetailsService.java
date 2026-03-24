package com.enterprise.auth.security;

import com.enterprise.auth.entity.User;
import com.enterprise.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Custom UserDetailsService implementation for Spring Security.
 * Loads user information from database for authentication.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Load user by email (username) for authentication.
     * Uses caching to improve performance for repeated lookups.
     *
     * @param email the email to look up
     * @return UserDetails for the user
     * @throws UsernameNotFoundException if user not found
     */
    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "userDetails", key = "#email", unless = "#result == null")
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.debug("Loading user by email: {}", email);
        
        User user = userRepository.findByEmailWithRolesAndPermissions(email)
                .orElseThrow(() -> {
                    log.warn("User not found with email: {}", email);
                    return new UsernameNotFoundException("User not found with email: " + email);
                });

        log.debug("User found: {}, enabled: {}, emailVerified: {}, accountLocked: {}", 
                user.getEmail(), user.isEnabled(), user.isEmailVerified(), user.isAccountLocked());
        
        return UserPrincipal.create(user);
    }

    /**
     * Load user by ID for JWT token validation.
     * Uses caching to improve performance for repeated lookups.
     *
     * @param id the user ID to look up
     * @return UserDetails for the user
     * @throws UsernameNotFoundException if user not found
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "userDetailsById", key = "#id", unless = "#result == null")
    public UserDetails loadUserById(UUID id) throws UsernameNotFoundException {
        log.debug("Loading user by ID: {}", id);
        
        User user = userRepository.findByIdWithRolesAndPermissions(id)
                .orElseThrow(() -> {
                    log.warn("User not found with ID: {}", id);
                    return new UsernameNotFoundException("User not found with ID: " + id);
                });

        log.debug("User found by ID: {}", user.getEmail());
        
        return UserPrincipal.create(user);
    }
}
