package com.josephhieu.auth_service.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "auth_credentials")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuthEntity {

    @Id
    UUID id;

    @Column(unique = true, nullable = false, length = 50)
    String username;

    @Column(nullable = false, length = 255)
    String password;

    @Builder.Default
    @Column(name = "is_active")
    Boolean isActive = true;

    @Column(name = "current_jti", length = 50)
    String currentJti;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    Set<UserRoleEntity> userRoles;
}
