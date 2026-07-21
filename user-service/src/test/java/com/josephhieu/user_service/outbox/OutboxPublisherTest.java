package com.josephhieu.user_service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.config.RabbitMQConfig;
import com.josephhieu.user_service.dto.event.UserDeleteEvent;
import com.josephhieu.user_service.entity.OutboxEvent;
import com.josephhieu.user_service.enums.OutboxStatus;
import com.josephhieu.user_service.repository.OutboxRepository;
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
    private UserDeleteEvent userDeleteEvent;
    private String samplePayload;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        eventId = UUID.randomUUID();
        samplePayload = "{\"userId\":\"" + UUID.randomUUID() + "\",\"username\":\"josephhieu\"}";

        pendingEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateType("USER")
                .eventType("USER_DELETE")
                .payload(samplePayload)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build();

        userDeleteEvent = new UserDeleteEvent(UUID.randomUUID(), "josephhieu");
    }

    @Test
    @DisplayName("Case 1: Không có sự kiện xóa nào cần xử lý -> Luồng kết thúc nhanh gọn")
    void publish_WhenNoEvents_ShouldDoNothing() {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(Collections.emptyList());

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));
        verify(outboxRepository, never()).save(any(OutboxEvent.class));
    }

    @Test
    @DisplayName("Case 2: Luồng hoàn hảo -> Đẩy RabbitMQ thành công lệnh xóa -> Cập nhật bản ghi thành SENT")
    void publish_WhenEventIsValid_ShouldPublishAndSetStatusSent() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));
        when(objectMapper.readValue(samplePayload, UserDeleteEvent.class)).thenReturn(userDeleteEvent);

        outboxPublisher.publish();

        ArgumentCaptor<CorrelationData> correlationCaptor = ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
                eq(RabbitMQConfig.USER_REGISTER_EXCHANGE),
                eq(RabbitMQConfig.USER_DELETE_ROUTING_KEY),
                (Object) eq(userDeleteEvent),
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
    @DisplayName("Case 3: Lỗi giải mã chuỗi Payload JSON -> Chuyển bản ghi sang FAILED + Tăng retryCount")
    void publish_WhenJsonParseExceptionOccurs_ShouldIncreaseRetryCountAndSetStatusFailed() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));
        when(objectMapper.readValue(samplePayload, UserDeleteEvent.class))
                .thenThrow(new RuntimeException("JSON structural error!"));

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());

        OutboxEvent savedEvent = eventCaptor.getValue();
        assertEquals(OutboxStatus.FAILED, savedEvent.getStatus());
        assertEquals(1, savedEvent.getRetryCount());
        assertEquals("JSON structural error!", savedEvent.getLastError());
    }

    @Test
    @DisplayName("Case 4: Hạ tầng mạng đứt, lỗi đẩy sang RabbitMQ -> Catch lỗi -> Đánh dấu FAILED để quét lại sau")
    void publish_WhenRabbitMQConnectionFails_ShouldIncreaseRetryCountAndSetStatusFailed() throws JsonProcessingException {
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));
        when(objectMapper.readValue(samplePayload, UserDeleteEvent.class)).thenReturn(userDeleteEvent);

        doThrow(new RuntimeException("RabbitMQ Broker lost link!"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        outboxPublisher.publish();

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());

        OutboxEvent savedEvent = eventCaptor.getValue();
        assertEquals(OutboxStatus.FAILED, savedEvent.getStatus());
        assertEquals(1, savedEvent.getRetryCount());
        assertEquals("RabbitMQ Broker lost link!", savedEvent.getLastError());
    }

    @Test
    @DisplayName("Case 5: Gặp sự kiện lạ khác -> Không xử lý đẩy hàng đợi nhưng vẫn set SENT để dọn dẹp hàng tồn")
    void publish_WhenEventTypeIsNotSupported_ShouldStillSetStatusSent() {
        pendingEvent.setEventType("LOG_AUDIT_EVENT");
        when(outboxRepository.findRetryableEvents(100)).thenReturn(List.of(pendingEvent));

        outboxPublisher.publish();

        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(1)).save(eventCaptor.capture());
        assertEquals(OutboxStatus.SENT, eventCaptor.getValue().getStatus());
    }
}