package com.enterprise.auth.repository;

import com.enterprise.auth.entity.IpWhitelist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IpWhitelistRepository extends JpaRepository<IpWhitelist, UUID> {

    Optional<IpWhitelist> findByIpAddress(String ipAddress);

    boolean existsByIpAddress(String ipAddress);

    @Query("SELECT i FROM IpWhitelist i WHERE i.enabled = true")
    List<IpWhitelist> findAllEnabled();

    boolean existsByIpAddressAndEnabled(String ipAddress, boolean enabled);
}
