package com.josephhieu.auth_service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.config.RabbitMQConfig;
import com.josephhieu.auth_service.dto.event.UserRegisterEvent;
import com.josephhieu.auth_service.entity.OutboxEvent;
import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.repository.OutboxRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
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

//            int updated = outboxRepository.markProcessing(event.getId());
//
//            if (updated == 0) {
//                continue;
//            }

            try {
                if ("USER_REGISTER".equals(event.getEventType())) {
                    CorrelationData correlationData = new CorrelationData(event.getId().toString());

                    rabbitTemplate.convertAndSend(
                            RabbitMQConfig.USER_REGISTER_EXCHANGE,
                            RabbitMQConfig.USER_REGISTER_ROUTING_KEY,
                            objectMapper.readValue(event.getPayload(), UserRegisterEvent.class),
                            correlationData
                    );

                    log.info("Đã đẩy lệnh tạo User sang RabbitMQ, chờ Broker phản hồi ACK cho event: {}", event.getId());

                    event.setRetryCount(event.getRetryCount() + 1);
                    outboxRepository.save(event);
                }
            } catch (Exception e) {
                log.error("Lỗi phân tích cú pháp hoặc gửi Outbox Event tạo User: {}", event.getId(), e);
                OutboxEvent latest = outboxRepository.findById(event.getId())
                                .orElseThrow(() -> new RuntimeException("Không tìm thấy sự kiện: " + event.getId()));
                latest.setStatus(OutboxStatus.FAILED);
                latest.setLastError("Serialization/Network Error: " + e.getMessage());
                outboxRepository.save(latest);
            }
        }
    }
}



/*package com.josephhieu.auth_service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.config.RabbitMQConfig;
import com.josephhieu.auth_service.dto.event.UserRegisterEvent;
import com.josephhieu.auth_service.entity.OutboxEvent;
import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.repository.OutboxRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
                if ("USER_REGISTER".equals(event.getEventType())) {

                    CorrelationData correlationData = new CorrelationData(event.getId().toString());

                    rabbitTemplate.convertAndSend(
                            RabbitMQConfig.USER_REGISTER_EXCHANGE,
                            RabbitMQConfig.USER_REGISTER_ROUTING_KEY,
                            objectMapper.readValue(event.getPayload(), UserRegisterEvent.class),
                            correlationData
                    );
                }

                log.info("Đã đẩy sang RabbitMQ, đang đợi Broker xác nhận (Confirm) cho event: {}", event.getId());

                event.setStatus(OutboxStatus.SENT);
                event.setPublishedAt(LocalDateTime.now());
                event.setLastError(null);
                outboxRepository.save(event);

                log.info("Published outbox event {}", event.getId());

            } catch (Exception e) {

                log.error(
                        "Failed to publish outbox event: {}",
                        event.getId(),
                        e
                );
                event.setStatus(OutboxStatus.FAILED);
                event.setRetryCount(event.getRetryCount() + 1);
                event.setLastError(e.getMessage());
                outboxRepository.save(event);
            }
        }
    }
}*/
