package com.enterprise.auth.repository;

import com.enterprise.auth.entity.PasswordHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PasswordHistoryRepository extends JpaRepository<PasswordHistory, UUID> {

    @Query("SELECT p FROM PasswordHistory p WHERE p.user.id = :userId ORDER BY p.createdAt DESC")
    List<PasswordHistory> findByUserIdOrderByCreatedAtDesc(@Param("userId") UUID userId);

    @Query(value = "SELECT * FROM password_history WHERE user_id = :userId ORDER BY created_at DESC LIMIT :limit", nativeQuery = true)
    List<PasswordHistory> findRecentByUserId(@Param("userId") UUID userId, @Param("limit") int limit);

    // Alias method for finding recent passwords
    default List<PasswordHistory> findRecentPasswords(UUID userId, int limit) {
        return findRecentByUserId(userId, limit);
    }

    @Modifying
    @Query(value = "DELETE FROM password_history WHERE id IN " +
            "(SELECT id FROM password_history WHERE user_id = :userId ORDER BY created_at DESC OFFSET :keepCount)", nativeQuery = true)
    void deleteOldPasswordHistory(@Param("userId") UUID userId, @Param("keepCount") int keepCount);

    // Alias method for deleting old passwords
    default void deleteOldPasswords(UUID userId, int keepCount) {
        deleteOldPasswordHistory(userId, keepCount);
    }

    @Query("SELECT COUNT(p) FROM PasswordHistory p WHERE p.user.id = :userId")
    int countByUserId(@Param("userId") UUID userId);
}
