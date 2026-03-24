package com.enterprise.auth.entity;

import com.enterprise.auth.entity.enums.SeatStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "seats", indexes = {
        @Index(name = "idx_seats_venue", columnList = "venue_id"),
        @Index(name = "idx_seats_event", columnList = "event_id"),
        @Index(name = "idx_seats_tier", columnList = "tier_id"),
        @Index(name = "idx_seats_section", columnList = "event_id, section")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_seats_event_section_row_number",
                columnNames = {"event_id", "section", "row_name", "seat_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tier_id")
    private TicketTier tier;

    @Column(nullable = false, length = 50)
    private String section;

    @Column(name = "row_name", nullable = false, length = 10)
    private String rowName;

    @Column(name = "seat_number", nullable = false)
    private Integer seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private SeatStatus status = SeatStatus.AVAILABLE;

    @Column(name = "price_override", precision = 10, scale = 2)
    private BigDecimal priceOverride;

    @Version
    @Column(nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Get effective price (override or tier price).
     */
    @Transient
    public BigDecimal getEffectivePrice() {
        if (priceOverride != null) {
            return priceOverride;
        }
        return tier != null ? tier.getPrice() : BigDecimal.ZERO;
    }

    /**
     * Get display label (e.g., "Section A, Row 1, Seat 5").
     */
    @Transient
    public String getDisplayLabel() {
        return String.format("Section %s, Row %s, Seat %d", section, rowName, seatNumber);
    }
}
