package com.josephhieu.auth_service.consumer;

import com.josephhieu.auth_service.dto.event.UserDeleteEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.UUID;

class UserDeleteDlqConsumerTest {

    private final UserDeleteDlqConsumer dlqConsumer = new UserDeleteDlqConsumer();

    @Test
    @DisplayName("Test DLQ Consumer chạy qua lệnh log không lỗi")
    void consume_ShouldExecuteWithoutException() {
        UserDeleteEvent event = new UserDeleteEvent(UUID.randomUUID(), "bad_user");
        dlqConsumer.consume(event);
    }
}