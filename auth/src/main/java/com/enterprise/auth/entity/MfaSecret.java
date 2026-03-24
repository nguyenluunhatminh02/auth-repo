package com.enterprise.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mfa_secrets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MfaSecret {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "secret_encrypted", nullable = false, length = 255)
    private String secretEncrypted;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = false;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "backup_codes_encrypted", columnDefinition = "TEXT")
    private String backupCodesEncrypted;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Helper methods for secret (maps to secretEncrypted)
    public String getSecret() {
        return this.secretEncrypted;
    }

    public void setSecret(String secret) {
        this.secretEncrypted = secret;
    }

    // Helper method to get userId
    public UUID getUserId() {
        return user != null ? user.getId() : null;
    }

    // Builder helpers
    public static class MfaSecretBuilder {
        private User user;
        private String secretEncrypted;

        public MfaSecretBuilder secret(String secret) {
            this.secretEncrypted = secret;
            return this;
        }

        public MfaSecretBuilder userId(UUID userId) {
            // Create a reference User with just the ID for JPA
            this.user = new User();
            this.user.setId(userId);
            return this;
        }
        
        public MfaSecretBuilder user(User user) {
            this.user = user;
            return this;
        }
    }
}
