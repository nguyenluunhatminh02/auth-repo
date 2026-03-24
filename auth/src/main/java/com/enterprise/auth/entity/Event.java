package com.enterprise.auth.entity;

import com.enterprise.auth.entity.enums.EventCategory;
import com.enterprise.auth.entity.enums.EventStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "events", indexes = {
        @Index(name = "idx_events_venue", columnList = "venue_id"),
        @Index(name = "idx_events_status", columnList = "status"),
        @Index(name = "idx_events_category", columnList = "category"),
        @Index(name = "idx_events_event_date", columnList = "event_date"),
        @Index(name = "idx_events_artist", columnList = "artist_name")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 500)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(name = "artist_name", length = 255)
    private String artistName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private EventCategory category = EventCategory.CONCERT;

    @Column(name = "event_date", nullable = false)
    private Instant eventDate;

    @Column(name = "doors_open_at")
    private Instant doorsOpenAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private EventStatus status = EventStatus.DRAFT;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    @Column(name = "total_tickets", nullable = false)
    @Builder.Default
    private Integer totalTickets = 0;

    @Column(name = "available_tickets", nullable = false)
    @Builder.Default
    private Integer availableTickets = 0;

    @Column(name = "on_sale_at")
    private Instant onSaleAt;

    @Column(name = "presale_at")
    private Instant presaleAt;

    @Column(name = "max_tickets_per_user", nullable = false)
    @Builder.Default
    private Integer maxTicketsPerUser = 4;

    @Column(name = "queue_enabled", nullable = false)
    @Builder.Default
    private Boolean queueEnabled = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    @Builder.Default
    private List<TicketTier> ticketTiers = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
