package com.enterprise.auth.repository;

import com.enterprise.auth.entity.TicketTier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TicketTierRepository extends JpaRepository<TicketTier, UUID> {

    List<TicketTier> findByEventIdOrderBySortOrderAsc(UUID eventId);

    @Modifying
    @Query("UPDATE TicketTier t SET t.availableQuantity = t.availableQuantity - :count, t.version = t.version + 1 " +
            "WHERE t.id = :tierId AND t.availableQuantity >= :count AND t.version = :version")
    int decrementAvailableQuantity(@Param("tierId") UUID tierId,
                                   @Param("count") int count,
                                   @Param("version") long version);

    @Modifying
    @Query("UPDATE TicketTier t SET t.availableQuantity = t.availableQuantity + :count " +
            "WHERE t.id = :tierId")
    int incrementAvailableQuantity(@Param("tierId") UUID tierId, @Param("count") int count);
}
