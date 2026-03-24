package com.enterprise.auth.repository;

import com.enterprise.auth.entity.OAuthAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OAuthAccountRepository extends JpaRepository<OAuthAccount, UUID> {

    Optional<OAuthAccount> findByProviderAndProviderUserId(String provider, String providerUserId);

    // Alias method for findByProviderAndProviderUserId
    default Optional<OAuthAccount> findByProviderAndProviderId(String provider, String providerId) {
        return findByProviderAndProviderUserId(provider, providerId);
    }

    @Query("SELECT o FROM OAuthAccount o WHERE o.user.id = :userId")
    List<OAuthAccount> findByUserId(@Param("userId") UUID userId);

    boolean existsByProviderAndProviderUserId(String provider, String providerUserId);

    @Modifying
    @Query("DELETE FROM OAuthAccount o WHERE o.user.id = :userId AND o.provider = :provider")
    void deleteByUserIdAndProvider(@Param("userId") UUID userId, @Param("provider") String provider);
}
