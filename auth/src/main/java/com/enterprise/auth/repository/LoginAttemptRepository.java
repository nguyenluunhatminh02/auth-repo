package com.enterprise.auth.repository;

import com.enterprise.auth.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, UUID> {

    @Query("SELECT COUNT(l) FROM LoginAttempt l WHERE l.user.id = :userId AND l.success = false AND l.attemptedAt > :since")
    int countFailedAttemptsByUserIdSince(@Param("userId") UUID userId, @Param("since") Instant since);

    @Query("SELECT COUNT(l) FROM LoginAttempt l WHERE l.ipAddress = :ipAddress AND l.success = false AND l.attemptedAt > :since")
    int countFailedAttemptsByIpAddressSince(@Param("ipAddress") String ipAddress, @Param("since") Instant since);

    @Query("SELECT l FROM LoginAttempt l WHERE l.user.id = :userId ORDER BY l.attemptedAt DESC")
    List<LoginAttempt> findByUserIdOrderByAttemptedAtDesc(@Param("userId") UUID userId);

    List<LoginAttempt> findByIpAddressOrderByAttemptedAtDesc(String ipAddress);

    @Query("SELECT l FROM LoginAttempt l WHERE l.user.id = :userId AND l.attemptedAt > :since ORDER BY l.attemptedAt DESC")
    List<LoginAttempt> findRecentAttemptsByUserId(@Param("userId") UUID userId, @Param("since") Instant since);
}
