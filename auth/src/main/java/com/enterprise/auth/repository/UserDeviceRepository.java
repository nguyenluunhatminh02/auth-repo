package com.enterprise.auth.repository;

import com.enterprise.auth.entity.UserDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserDeviceRepository extends JpaRepository<UserDevice, UUID> {

    Optional<UserDevice> findByDeviceId(String deviceId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId")
    List<UserDevice> findByUserId(@Param("userId") UUID userId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId")
    List<UserDevice> findByUserIdDirect(@Param("userId") UUID userId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId ORDER BY d.lastActiveAt DESC")
    List<UserDevice> findByUserIdOrderByLastActiveAtDesc(@Param("userId") UUID userId);

    @Query("SELECT COUNT(d) FROM UserDevice d WHERE d.user.id = :userId")
    int countByUserId(@Param("userId") UUID userId);

    @Query("SELECT COUNT(d) FROM UserDevice d WHERE d.user.id = :userId AND d.active = true")
    long countActiveDevices(@Param("userId") UUID userId);

    boolean existsByDeviceId(String deviceId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId AND d.deviceId = :deviceId")
    Optional<UserDevice> findByUserIdAndDeviceId(@Param("userId") UUID userId, @Param("deviceId") String deviceId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId AND d.active = :active")
    List<UserDevice> findByUserIdAndActive(@Param("userId") UUID userId, @Param("active") boolean active);

    @Modifying
    @Query("DELETE FROM UserDevice d WHERE d.user.id = :userId")
    void deleteAllByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM UserDevice d WHERE d.user.id = :userId AND d.deviceId != :currentDeviceId")
    void deleteAllByUserIdExceptDevice(@Param("userId") UUID userId, @Param("currentDeviceId") String currentDeviceId);

    @Query("SELECT d FROM UserDevice d WHERE d.user.id = :userId ORDER BY d.lastActiveAt ASC")
    List<UserDevice> findOldestDevicesByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE UserDevice d SET d.lastActiveAt = :lastActiveAt WHERE d.deviceId = :deviceId")
    void updateLastActiveAt(@Param("deviceId") String deviceId, @Param("lastActiveAt") Instant lastActiveAt);

    @Modifying
    @Query("UPDATE UserDevice d SET d.lastActiveAt = :lastActiveAt WHERE d.user.id = :userId AND d.deviceId = :deviceId")
    void updateLastActiveAt(@Param("userId") UUID userId, @Param("deviceId") String deviceId, @Param("lastActiveAt") Instant lastActiveAt);

    @Modifying
    @Query("UPDATE UserDevice d SET d.active = false WHERE d.user.id = :userId AND d.deviceId = :deviceId")
    void deactivateDevice(@Param("userId") UUID userId, @Param("deviceId") String deviceId);

    @Modifying
    @Query("UPDATE UserDevice d SET d.active = false WHERE d.user.id = :userId")
    void deactivateAllDevices(@Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE UserDevice d SET d.active = false WHERE d.user.id = :userId AND d.deviceId != :currentDeviceId")
    void deactivateOtherDevices(@Param("userId") UUID userId, @Param("currentDeviceId") String currentDeviceId);
}
