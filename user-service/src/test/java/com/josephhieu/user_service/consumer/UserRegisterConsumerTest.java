package com.josephhieu.user_service.consumer;

import com.josephhieu.user_service.dto.event.UserRegisterEvent;
import com.josephhieu.user_service.entity.UserEntity;
import com.josephhieu.user_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserRegisterConsumerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private Message amqpMessage;

    @InjectMocks
    private UserRegisterConsumer userRegisterConsumer;

    private UserRegisterEvent sampleEvent;
    private UUID userId;
    private String username;
    private String idempotentKey;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        username = "josephhieu";
        idempotentKey = "idempotent:register:" + userId;

        sampleEvent = new UserRegisterEvent(
                userId,
                username,
                "Nguyen Hoang Hieu",
                22,
                LocalDateTime.now()
        );

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("Case 1: Tin nhắn bị trùng lặp -> Chặn đứng lập tức, không chạm vào Database")
    void consumeUserRegisterEvent_WhenMessageIsDuplicate_ShouldReturnImmediately() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(false);

        userRegisterConsumer.consumeUserRegisterEvent(sampleEvent, amqpMessage);

        verify(userRepository, never()).existsByUsername(anyString());
        verify(userRepository, never()).save(any(UserEntity.class));
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("Case 2: Luồng chạy hoàn hảo -> Hồ sơ mới -> Lưu UserDB thành công + Đánh dấu SUCCESS")
    void consumeUserRegisterEvent_WhenNewUserAndNotExists_ShouldSaveUserAndSetSuccess() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        when(userRepository.existsByUsername(username)).thenReturn(false);

        userRegisterConsumer.consumeUserRegisterEvent(sampleEvent, amqpMessage);

        ArgumentCaptor<UserEntity> userCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository, times(1)).save(userCaptor.capture());

        UserEntity savedUser = userCaptor.getValue();
        assertEquals(userId, savedUser.getId());
        assertEquals(username, savedUser.getUsername());
        assertEquals("Nguyen Hoang Hieu", savedUser.getFullname());
        assertEquals(22, savedUser.getAge());

        verify(valueOperations, times(1)).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }

    @Test
    @DisplayName("Case 3: Hồ sơ đã tồn tại sẵn dưới DB -> Bỏ qua không lưu đè nhưng vẫn phải chốt SUCCESS Redis")
    void consumeUserRegisterEvent_WhenUserAlreadyExistsInDB_ShouldLogWarningAndSetSuccess() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        when(userRepository.existsByUsername(username)).thenReturn(true);

        userRegisterConsumer.consumeUserRegisterEvent(sampleEvent, amqpMessage);

        verify(userRepository, never()).save(any(UserEntity.class));

        verify(valueOperations, times(1)).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }

    @Test
    @DisplayName("Case 4: Gặp sự cố kết nối DB hoặc hạ tầng -> Khối catch phải delete key Redis để chờ RabbitMQ Retry")
    void consumeUserRegisterEvent_WhenExceptionOccurs_ShouldDeleteKeyAndThrowException() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        when(userRepository.existsByUsername(username)).thenThrow(new RuntimeException("PostgreSQL Connection Lost!"));

        assertThrows(RuntimeException.class, () -> {
            userRegisterConsumer.consumeUserRegisterEvent(sampleEvent, amqpMessage);
        });

        verify(redisTemplate, times(1)).delete(idempotentKey);
        verify(valueOperations, never()).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }
}