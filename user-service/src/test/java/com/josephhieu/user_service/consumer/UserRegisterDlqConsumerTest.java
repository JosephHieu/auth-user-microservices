package com.josephhieu.user_service.consumer;

import com.josephhieu.user_service.dto.event.UserRegisterEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

class UserRegisterDlqConsumerTest {

    private final UserRegisterDlqConsumer dlqConsumer = new UserRegisterDlqConsumer();

    @Test
    @DisplayName("Test DLQ Consumer in log sự cố không văng Exception")
    void consume_ShouldExecuteSuccessfullyWithoutErrors() {
        UserRegisterEvent event = new UserRegisterEvent(
                UUID.randomUUID(),
                "error_user",
                "Failed Profile",
                0,
                LocalDateTime.now()
        );

        dlqConsumer.consume(event);
    }
}