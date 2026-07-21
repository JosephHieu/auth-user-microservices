package com.josephhieu.auth_service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.config.RabbitMQConfig;
import com.josephhieu.auth_service.dto.event.UserRegisterEvent;
import com.josephhieu.auth_service.entity.OutboxEvent;
import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.repository.OutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxPublisher outboxPublisher;

    private OutboxEvent pendingEvent;
    private UserRegisterEvent userRegisterEvent;
    private String samplePayload;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        eventId = UUID.randomUUID();
        samplePayload = "{\"username\":\"josephhieu\",\"fullname\":\"Nguyen Hoang Hieu\"}";

        pendingEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateType("AUTH")
                .eventType("USER_REGISTER")
                .payload(samplePayload)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();

        userRegisterEvent = new UserRegisterEvent(
                UUID.randomUUID(),
                "josephhieu",
                "Nguyen Hoang Hieu",
                22,
                LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("Case 1: Không có event nào cần xử lý -> Vòng lặp không chạy, kết thúc êm đẹp")
    void publish_WhenNoEvents_ShouldDoNothing() {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(Collections.emptyList());

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(Object.class),
                any(CorrelationData.class)
        );
        verify(outboxRepository, never()).save(any(OutboxEvent.class));
    }

    @Test
    @DisplayName("Case 2: Luồng chạy hoàn hảo -> Parse JSON tốt, đẩy RabbitMQ thành công -> Cập nhật trạng thái SENT")
    void publish_WhenEventIsValid_ShouldPublishAndSetStatusSent() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));

        when(objectMapper.readValue(samplePayload, UserRegisterEvent.class)).thenReturn(userRegisterEvent);

        outboxPublisher.publish();

        ArgumentCaptor<CorrelationData> correlationCaptor = ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq(RabbitMQConfig.USER_REGISTER_EXCHANGE),
                eq(RabbitMQConfig.USER_REGISTER_ROUTING_KEY),
                (Object) eq(userRegisterEvent),
                correlationCaptor.capture()
        );
        assertEquals(eventId.toString(), correlationCaptor.getValue().getId());

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());

        OutboxEvent savedEvent = eventCaptor.getValue();
        assertEquals(OutboxStatus.SENT, savedEvent.getStatus());
        assertNotNull(savedEvent.getPublishedAt());
        assertNull(savedEvent.getLastError());
    }

    @Test
    @DisplayName("Case 3: Lỗi Parse JSON (ObjectMapper lỗi) -> Rơi vào block catch -> Tăng retryCount + Set FAILED")
    void publish_WhenJsonParseExceptionOccurs_ShouldIncreaseRetryCountAndSetStatusFailed() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));

        when(objectMapper.readValue(samplePayload, UserRegisterEvent.class))
                .thenThrow(new RuntimeException("JSON corrupted!"));

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(Object.class),
                any(CorrelationData.class)
        );

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());

        OutboxEvent savedEvent = eventCaptor.getValue();
        assertEquals(OutboxStatus.FAILED, savedEvent.getStatus());
        assertEquals(1, savedEvent.getRetryCount()); // 0 -> 1
        assertEquals("JSON corrupted!", savedEvent.getLastError());
        assertNull(savedEvent.getPublishedAt());
    }

    @Test
    @DisplayName("Case 4: Lỗi kết nối mạng RabbitMQ Broker -> Rơi vào block catch -> Tăng retryCount + Set FAILED")
    void publish_WhenRabbitMQConnectionFails_ShouldIncreaseRetryCountAndSetStatusFailed() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));

        when(objectMapper.readValue(samplePayload, UserRegisterEvent.class)).thenReturn(userRegisterEvent);

        doThrow(new RuntimeException("RabbitMQ Broker unreachable!"))
                .when(rabbitTemplate).convertAndSend(
                        anyString(),
                        anyString(),
                        any(Object.class),
                        any(CorrelationData.class)
                );

        outboxPublisher.publish();

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());

        OutboxEvent savedEvent = eventCaptor.getValue();
        assertEquals(OutboxStatus.FAILED, savedEvent.getStatus());
        assertEquals(1, savedEvent.getRetryCount());
        assertEquals("RabbitMQ Broker unreachable!", savedEvent.getLastError());
    }

    @Test
    @DisplayName("Case 5: Gặp Event loại khác (Không phải USER_REGISTER) -> Bỏ qua không gửi RabbitMQ nhưng vẫn set SENT để dọn dẹp")
    void publish_WhenEventTypeIsNotSupported_ShouldStillSetStatusSent() {
        pendingEvent.setEventType("UNKNOWN_EVENT");
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(
                anyString(),
                anyString(),
                any(Object.class),
                any(CorrelationData.class)
        );

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());
        assertEquals(OutboxStatus.SENT, eventCaptor.getValue().getStatus());
    }
}