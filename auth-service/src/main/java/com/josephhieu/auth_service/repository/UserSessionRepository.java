package com.josephhieu.auth_service.repository;

import com.josephhieu.auth_service.entity.UserSessionEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSessionEntity, Long> {

    @EntityGraph(attributePaths = {"authEntity"})
    Optional<UserSessionEntity> findByRefreshToken(String refreshToken);

    @Modifying
    @Transactional
    void deleteByAuthEntityId(UUID authEntityId);
}
