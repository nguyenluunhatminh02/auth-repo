package com.enterprise.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "password_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PasswordHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Helper method to get userId
    public UUID getUserId() {
        return user != null ? user.getId() : null;
    }

    // Builder helper
    public static class PasswordHistoryBuilder {
        private User user;

        public PasswordHistoryBuilder userId(UUID userId) {
            // Create a reference User with just the ID for JPA
            this.user = new User();
            this.user.setId(userId);
            return this;
        }
        
        public PasswordHistoryBuilder user(User user) {
            this.user = user;
            return this;
        }
    }
}
