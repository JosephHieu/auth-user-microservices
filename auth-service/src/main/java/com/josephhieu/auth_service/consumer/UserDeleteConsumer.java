package com.josephhieu.auth_service.consumer;

import com.josephhieu.auth_service.config.RabbitMQConfig;
import com.josephhieu.auth_service.dto.event.UserDeleteEvent;
import com.josephhieu.auth_service.repository.AuthRepository;
import com.josephhieu.auth_service.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Component
@Slf4j
@RequiredArgsConstructor
public class UserDeleteConsumer {

    private final AuthRepository authRepository;
    private final UserSessionRepository userSessionRepository;
    private final StringRedisTemplate redisTemplate;

    @RabbitListener(queues = RabbitMQConfig.USER_DELETE_QUEUE)
    @Transactional
    public void consumerUserDeleteEvent(UserDeleteEvent event, Message message) {

        String idempotentKey = "idempotent:delete:" + event.userId();

        Boolean isNewMessage = redisTemplate.opsForValue()
                .setIfAbsent(idempotentKey, "PROCESSING", Duration.ofDays(1));

        if (Boolean.FALSE.equals(isNewMessage)) {
            log.warn("[IDEMPOTENCY] Bỏ qua message xóa User trùng lặp hoặc đang xử lý. Key: {}", idempotentKey);
            return;
        }

        try {
            log.info("[RABBITMQ] Đang xử lý XÓA VĨNH VIỄN danh tính cho username: {}", event.username());

            authRepository.findByUsername(event.username())
                    .ifPresentOrElse(
                            authEntity -> {
                                userSessionRepository.deleteByAuthEntityId(authEntity.getId());
                                authRepository.deleteByUsername(event.username());
                                log.info("[SUCCESS] Đã xóa hoàn toàn Credentials của user {}", event.username());
                            },
                            () -> log.warn("Không tìm thấy user {} dưới DB (Có thể đã bị xóa trước đó bởi request khác).", event.username())
                    );

            redisTemplate.opsForValue().set(idempotentKey, "SUCCESS", Duration.ofDays(1));

        } catch (Exception e) {
            redisTemplate.delete(idempotentKey);
            log.error("[ERROR] Lỗi xử lý Message xóa User, đã giải phóng idempotent key. Lý do: {}", e.getMessage());
            throw e;
        }
    }
}