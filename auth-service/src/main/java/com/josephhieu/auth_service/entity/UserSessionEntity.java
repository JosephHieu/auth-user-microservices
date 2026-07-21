package com.josephhieu.auth_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_sessions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    AuthEntity authEntity;

    @Column(name = "refresh_token", nullable = false, unique = true, length = 500)
    String refreshToken;

    @Builder.Default
    @Column(name = "is_valid")
    Boolean isValid = true;

    @Column(name = "expires_at", nullable = false)
    LocalDateTime expiresAt;
}