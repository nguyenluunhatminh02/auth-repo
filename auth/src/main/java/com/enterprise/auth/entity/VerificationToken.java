package com.enterprise.auth.entity;

import com.enterprise.auth.entity.enums.TokenType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verification_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 255)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private TokenType type;

    @Column(name = "is_used", nullable = false)
    @Builder.Default
    private boolean used = false;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    // Helper method to get userId
    public UUID getUserId() {
        return user != null ? user.getId() : null;
    }

    // Builder helpers
    public static class VerificationTokenBuilder {
        private User user;
        private String tokenHash;
        private TokenType type;
        
        public VerificationTokenBuilder token(String token) {
            this.tokenHash = token;
            return this;
        }

        public VerificationTokenBuilder tokenType(TokenType tokenType) {
            this.type = tokenType;
            return this;
        }

        public VerificationTokenBuilder userId(UUID userId) {
            // Create a reference User with just the ID for JPA
            this.user = new User();
            this.user.setId(userId);
            return this;
        }
        
        public VerificationTokenBuilder user(User user) {
            this.user = user;
            return this;
        }
    }
}
