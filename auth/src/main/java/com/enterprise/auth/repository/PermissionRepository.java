package com.enterprise.auth.repository;

import com.enterprise.auth.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PermissionRepository extends JpaRepository<Permission, UUID> {

    Optional<Permission> findByName(String name);

    Optional<Permission> findByResourceAndAction(String resource, String action);

    boolean existsByName(String name);
}
