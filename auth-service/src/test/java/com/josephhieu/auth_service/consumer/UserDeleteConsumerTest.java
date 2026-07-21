package com.josephhieu.auth_service.consumer;

import com.josephhieu.auth_service.dto.event.UserDeleteEvent;
import com.josephhieu.auth_service.entity.AuthEntity;
import com.josephhieu.auth_service.repository.AuthRepository;
import com.josephhieu.auth_service.repository.UserSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserDeleteConsumerTest {

    @Mock
    private AuthRepository authRepository;

    @Mock
    private UserSessionRepository userSessionRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private Message amqpMessage;

    @InjectMocks
    private UserDeleteConsumer userDeleteConsumer;

    private UserDeleteEvent sampleEvent;
    private UUID userId;
    private String username;
    private String idempotentKey;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        username = "josephhieu";
        sampleEvent = new UserDeleteEvent(userId, username);
        idempotentKey = "idempotent:delete:" + userId;

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("Case 1: Message bị trùng lặp hoặc đang xử lý -> Dừng ngay lập tức (Branch Idempotent = False)")
    void consumerUserDeleteEvent_WhenMessageIsDuplicate_ShouldReturnImmediately() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(false);

        userDeleteConsumer.consumerUserDeleteEvent(sampleEvent, amqpMessage);

        verify(authRepository, never()).findByUsername(anyString());
        verify(userSessionRepository, never()).deleteByAuthEntityId(any(UUID.class));
        verify(authRepository, never()).deleteByUsername(anyString());

        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("Case 2: Luồng hoàn hảo -> Message mới, User có tồn tại -> Xóa DB + Set SUCCESS")
    void consumerUserDeleteEvent_WhenUserExists_ShouldDeleteDataAndSetSuccess() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        AuthEntity mockAuth = AuthEntity.builder().id(userId).username(username).build();
        when(authRepository.findByUsername(username)).thenReturn(Optional.of(mockAuth));

        userDeleteConsumer.consumerUserDeleteEvent(sampleEvent, amqpMessage);

        verify(userSessionRepository, times(1)).deleteByAuthEntityId(userId);
        verify(authRepository, times(1)).deleteByUsername(username);
        verify(valueOperations, times(1)).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }

    @Test
    @DisplayName("Case 3: Message mới nhưng User không tồn tại ở DB -> Bỏ qua êm đẹp (Branch ifPresentOrElse - False)")
    void consumerUserDeleteEvent_WhenUserDoesNotExist_ShouldLogWarningAndSetSuccess() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        when(authRepository.findByUsername(username)).thenReturn(Optional.empty());

        userDeleteConsumer.consumerUserDeleteEvent(sampleEvent, amqpMessage);

        verify(userSessionRepository, never()).deleteByAuthEntityId(any(UUID.class));
        verify(authRepository, never()).deleteByUsername(anyString());
        verify(valueOperations, times(1)).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }

    @Test
    @DisplayName("Case 4: DB lỗi đột xuất -> Phải xóa Idempotent Key trên Redis và ném lại Exception (Mạch Catch)")
    void consumerUserDeleteEvent_WhenExceptionOccurs_ShouldDeleteKeyAndThrowException() {
        when(valueOperations.setIfAbsent(eq(idempotentKey), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        when(authRepository.findByUsername(username)).thenThrow(new RuntimeException("Database sập nguồn!"));

        assertThrows(RuntimeException.class, () -> {
            userDeleteConsumer.consumerUserDeleteEvent(sampleEvent, amqpMessage);
        });

        verify(redisTemplate, times(1)).delete(idempotentKey);

        verify(valueOperations, never()).set(eq(idempotentKey), eq("SUCCESS"), any(Duration.class));
    }
}