package com.josephhieu.user_service.config;

import com.josephhieu.user_service.repository.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
@RequiredArgsConstructor
public class RabbitMQCallbackConfig implements ApplicationListener<ApplicationReadyEvent> {

    private final RabbitTemplate rabbitTemplate;
    private final OutboxRepository outboxRepository;

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        log.info("[RABBITMQ] Ứng dụng đã khởi động xong hoàn toàn. Tiến hành cấu hình Publisher Confirms & Callbacks...");

        rabbitTemplate.setReturnsCallback(returned -> {
            String eventId = returned.getMessage().getMessageProperties().getHeader("spring_returned_message_correlation");
            log.error("[RABBITMQ RETURN - USER] Định tuyến xóa User thất bại! EventId: {}, RoutingKey: {}, Lý do: {}",
                    eventId, returned.getRoutingKey(), returned.getReplyText());
            if (eventId != null) {
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(com.josephhieu.user_service.enums.OutboxStatus.FAILED);
                    outbox.setLastError("Sai Routing Key định tuyến xóa!");
                    outboxRepository.save(outbox);
                });
            }
        });

        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (correlationData == null) return;
            String eventId = correlationData.getId();

            if (ack) {
                log.info("[RABBITMQ ACK - USER] Broker đã nhận lệnh xóa an toàn cho event: {}", eventId);
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(com.josephhieu.user_service.enums.OutboxStatus.SENT);
                    outbox.setPublishedAt(java.time.LocalDateTime.now());
                    outbox.setLastError(null);
                    outboxRepository.save(outbox);
                });
            } else {
                log.error("[RABBITMQ NACK - USER] Broker từ chối lệnh xóa! Event: {}, Lý do: {}", eventId, cause);
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(com.josephhieu.user_service.enums.OutboxStatus.FAILED);
                    outbox.setRetryCount(outbox.getRetryCount() + 1);
                    outbox.setLastError("NACK: " + cause);
                    outboxRepository.save(outbox);
                });
            }
        });
    }
}