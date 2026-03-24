package com.enterprise.auth.repository;

import com.enterprise.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE u.email = :email")
    Optional<User> findByEmailWithRolesAndPermissions(@Param("email") String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE u.id = :id")
    Optional<User> findByIdWithRolesAndPermissions(@Param("id") UUID id);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.devices WHERE u.id = :id")
    Optional<User> findByIdWithDevices(@Param("id") UUID id);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.oauthAccounts WHERE u.id = :id")
    Optional<User> findByIdWithOAuthAccounts(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE User u SET u.lastLoginAt = :lastLoginAt WHERE u.id = :userId")
    void updateLastLoginAt(@Param("userId") UUID userId, @Param("lastLoginAt") Instant lastLoginAt);

    @Modifying
    @Query("UPDATE User u SET u.emailVerified = true, u.emailVerifiedAt = :verifiedAt WHERE u.id = :userId")
    void verifyEmail(@Param("userId") UUID userId, @Param("verifiedAt") Instant verifiedAt);

    @Modifying
    @Query("UPDATE User u SET u.accountLocked = :locked, u.lockedUntil = :lockedUntil WHERE u.id = :userId")
    void updateAccountLockStatus(@Param("userId") UUID userId, @Param("locked") boolean locked, @Param("lockedUntil") Instant lockedUntil);

    @Modifying
    @Query("UPDATE User u SET u.mfaEnabled = :enabled WHERE u.id = :userId")
    void updateMfaStatus(@Param("userId") UUID userId, @Param("enabled") boolean enabled);
}
