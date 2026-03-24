package com.enterprise.auth.repository;

import com.enterprise.auth.entity.MfaSecret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MfaSecretRepository extends JpaRepository<MfaSecret, UUID> {

    @Query("SELECT m FROM MfaSecret m WHERE m.user.id = :userId")
    Optional<MfaSecret> findByUserId(@Param("userId") UUID userId);

    @Query("SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false END FROM MfaSecret m WHERE m.user.id = :userId")
    boolean existsByUserId(@Param("userId") UUID userId);

    @Query("SELECT m FROM MfaSecret m WHERE m.user.id = :userId AND m.enabled = :enabled")
    Optional<MfaSecret> findByUserIdAndEnabled(@Param("userId") UUID userId, @Param("enabled") boolean enabled);

    @Modifying
    @Query("DELETE FROM MfaSecret m WHERE m.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
