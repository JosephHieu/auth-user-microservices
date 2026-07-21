package com.josephhieu.auth_service.repository;

import com.josephhieu.auth_service.entity.AuthEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AuthRepository extends JpaRepository<AuthEntity, UUID> {

    @Query("SELECT a FROM AuthEntity a LEFT JOIN FETCH a.userRoles ur LEFT JOIN FETCH ur.role WHERE a.username = :username")    Optional<AuthEntity> findByUsername(String username);
    boolean existsByUsername(String username);

    @Modifying
    @Transactional
    void deleteByUsername(String username);
}
