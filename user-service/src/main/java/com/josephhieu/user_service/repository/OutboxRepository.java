package com.josephhieu.user_service.repository;

import com.josephhieu.user_service.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query("""
           SELECT e
           FROM OutboxEvent e
           WHERE e.status IN (
                com.josephhieu.user_service.enums.OutboxStatus.PENDING,
                com.josephhieu.user_service.enums.OutboxStatus.FAILED
           ) 
           AND e.retryCount < :maxRetry
           ORDER BY e.createdAt
           """)
    List<OutboxEvent> findRetryableEvents(@Param("maxRetry") int maxRetry);
}
