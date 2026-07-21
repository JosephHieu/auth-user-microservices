package com.josephhieu.user_service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.config.RabbitMQConfig;
import com.josephhieu.user_service.dto.event.UserDeleteEvent;
import com.josephhieu.user_service.entity.OutboxEvent;
import com.josephhieu.user_service.enums.OutboxStatus;
import com.josephhieu.user_service.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private static final int MAX_RETRY = 100;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publish() {
        List<OutboxEvent> events = outboxRepository.findRetryableEvents(MAX_RETRY);

        for (OutboxEvent event : events) {
            try {
                if ("USER_DELETE".equals(event.getEventType())) {
                    CorrelationData correlationData = new CorrelationData(event.getId().toString());

                    rabbitTemplate.convertAndSend(
                            RabbitMQConfig.USER_REGISTER_EXCHANGE,
                            RabbitMQConfig.USER_DELETE_ROUTING_KEY,
                            objectMapper.readValue(event.getPayload(), UserDeleteEvent.class),
                            correlationData
                    );
                    log.info("Đã đẩy lệnh xóa sang RabbitMQ, chờ Broker phản hồi ACK cho event: {}", event.getId());

                    event.setRetryCount(event.getRetryCount() + 1);
                    outboxRepository.save(event);
                }
            } catch (Exception e) {
                log.error("Lỗi phân tích cú pháp Payload outbox event xóa: {}", event.getId(), e);
                event.setStatus(OutboxStatus.FAILED);
                event.setLastError("Serialization Error: " + e.getMessage());
                outboxRepository.save(event);
            }
        }
    }
}




































/*package com.josephhieu.user_service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.config.RabbitMQConfig;
import com.josephhieu.user_service.dto.event.UserDeleteEvent;
import com.josephhieu.user_service.entity.OutboxEvent;
import com.josephhieu.user_service.enums.OutboxStatus;
import com.josephhieu.user_service.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private static final int MAX_RETRY = 100;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publish() {

        List<OutboxEvent> events = outboxRepository.findRetryableEvents(MAX_RETRY);

        for (OutboxEvent event : events) {
            try {
                if ("USER_DELETE".equals(event.getEventType())) {

                    CorrelationData correlationData = new CorrelationData(event.getId().toString());

                    rabbitTemplate.convertAndSend(
                            RabbitMQConfig.USER_REGISTER_EXCHANGE,
                            RabbitMQConfig.USER_DELETE_ROUTING_KEY,
                            objectMapper.readValue(
                                    event.getPayload(),
                                    UserDeleteEvent.class
                            ),
                            correlationData
                    );
                    log.info("Đã đẩy lệnh xóa sang RabbitMQ, chờ Broker phản hồi cho event: {}", event.getId());
                }

                event.setStatus(OutboxStatus.SENT);
                event.setPublishedAt(LocalDateTime.now());
                event.setLastError(null);
                outboxRepository.save(event);
            } catch (Exception e) {

                event.setStatus(OutboxStatus.FAILED);
                event.setRetryCount(event.getRetryCount() + 1);
                event.setLastError(e.getMessage());
                outboxRepository.save(event);
                log.error(
                        "Publish event failed: {}",
                        event.getId(),
                        e
                );
            }
        }
    }
}*/
