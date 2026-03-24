package com.enterprise.auth.repository;

import com.enterprise.auth.entity.VerificationToken;
import com.enterprise.auth.entity.enums.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

    Optional<VerificationToken> findByTokenHash(String tokenHash);

    Optional<VerificationToken> findByTokenHashAndType(String tokenHash, TokenType type);

    @Query("SELECT t FROM VerificationToken t WHERE t.user.id = :userId AND t.type = :type")
    Optional<VerificationToken> findByUserIdAndType(@Param("userId") UUID userId, @Param("type") TokenType type);

    @Query("SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END FROM VerificationToken t WHERE t.user.id = :userId AND t.type = :type")
    boolean existsByUserIdAndType(@Param("userId") UUID userId, @Param("type") TokenType type);

    @Modifying
    @Query("DELETE FROM VerificationToken t WHERE t.user.id = :userId AND t.type = :type")
    void deleteByUserIdAndType(@Param("userId") UUID userId, @Param("type") TokenType type);

    @Modifying
    @Query("DELETE FROM VerificationToken t WHERE t.expiresAt < :now")
    void deleteAllExpired(@Param("now") Instant now);

    @Query("SELECT t FROM VerificationToken t WHERE t.user.id = :userId AND t.type = :type AND t.expiresAt > :now")
    Optional<VerificationToken> findValidTokenByUserIdAndType(
            @Param("userId") UUID userId,
            @Param("type") TokenType type,
            @Param("now") Instant now);

    // Alias method for finding by token and type
    @Query("SELECT t FROM VerificationToken t WHERE t.tokenHash = :token AND t.type = :tokenType")
    Optional<VerificationToken> findByTokenAndTokenType(@Param("token") String token, @Param("tokenType") TokenType tokenType);

    // Invalidate (mark as used) all tokens for a user and type
    @Modifying
    @Query("UPDATE VerificationToken t SET t.used = true WHERE t.user.id = :userId AND t.type = :type AND t.used = false")
    void invalidateTokensByUserIdAndType(@Param("userId") UUID userId, @Param("type") TokenType type);
}
