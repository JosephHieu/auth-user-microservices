package com.josephhieu.auth_service.config;

import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.repository.OutboxRepository;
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
            log.error("[RABBITMQ RETURN] Thất bại! Sai Routing Key nên tin nhắn bị drop khỏi Exchange. EventId: {}, RoutingKey: {}, Lý do: {}",
                    eventId, returned.getRoutingKey(), returned.getReplyText());
            if (eventId != null) {
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(com.josephhieu.auth_service.enums.OutboxStatus.FAILED);
                    outbox.setLastError("RabbitMQ Return: No route to queue. Kiểm tra lại Routing Key!");
                    outboxRepository.save(outbox);
                });
            }
        });

        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (correlationData == null) return;
            String eventId = correlationData.getId();

            if (ack) {
                log.info("[RABBITMQ ACK] Xác nhận thành công! Broker đã lưu an toàn event: {}", eventId);
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(OutboxStatus.SENT);
                    outbox.setPublishedAt(java.time.LocalDateTime.now());
                    outbox.setLastError(null);
                    outboxRepository.save(outbox);
                });
            } else {
                log.error("[RABBITMQ NACK] Broker từ chối nhận tin nhắn cho event: {}. Lý do: {}", eventId, cause);
                outboxRepository.findById(UUID.fromString(eventId)).ifPresent(outbox -> {
                    outbox.setStatus(OutboxStatus.FAILED);
                    outbox.setRetryCount(outbox.getRetryCount() + 1);
                    outbox.setLastError("RabbitMQ NACK: " + cause);
                    outboxRepository.save(outbox);
                });
            }
        });
    }
}