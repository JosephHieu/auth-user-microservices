package com.josephhieu.user_service.consumer;

import com.josephhieu.user_service.config.RabbitMQConfig;
import com.josephhieu.user_service.dto.event.UserRegisterEvent;
import com.josephhieu.user_service.entity.UserEntity;
import com.josephhieu.user_service.repository.UserRepository;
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
public class UserRegisterConsumer {

    private final UserRepository userRepository;
    private final StringRedisTemplate redisTemplate;

    @RabbitListener(queues = RabbitMQConfig.USER_REGISTER_QUEUE, concurrency = "10")
    @Transactional
    public void consumeUserRegisterEvent(UserRegisterEvent event, Message message) {

        String idempotentKey = "idempotent:register:" + event.userId();

        Boolean isNewMessage = redisTemplate.opsForValue()
                .setIfAbsent(idempotentKey, "PROCESSING", Duration.ofDays(1));

        if (Boolean.FALSE.equals(isNewMessage)) {
            log.warn("[IDEMPOTENCY] Bỏ qua message tạo User trùng lặp hoặc đang xử lý. Key: {}", idempotentKey);
            return;
        }

        try {

            if (true) {
                throw new RuntimeException("DB sập giả lập");
            }

            log.info("[RABBITMQ] Đang xử lý tạo hồ sơ cá nhân cho Username: {}", event.username());

            if (userRepository.existsByUsername(event.username())) {
                log.warn("Hồ sơ cho username '{}' đã tồn tại dưới DB.", event.username());
                redisTemplate.opsForValue().set(idempotentKey, "SUCCESS", Duration.ofDays(1));
                return;
            }

            UserEntity userEntity = UserEntity.builder()
                    .id(event.userId())
                    .username(event.username())
                    .fullname(event.fullname())
                    .age(event.age())
                    .createdAt(event.createdAt())
                    .updatedAt(event.createdAt())
                    .build();

            userRepository.save(userEntity);

            redisTemplate.opsForValue().set(idempotentKey, "SUCCESS", Duration.ofDays(1));
            log.info("[SUCCESS] Đã khởi tạo hồ sơ cá nhân cho '{}'!", event.username());

        } catch (Exception e) {
            redisTemplate.delete(idempotentKey);
            log.error("[ERROR] Lỗi xử lý Message tạo User, đã giải phóng idempotent key. Lý do: {}", e.getMessage());
            throw e;
        }
    }
}