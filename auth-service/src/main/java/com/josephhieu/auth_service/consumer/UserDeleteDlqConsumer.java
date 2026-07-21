package com.josephhieu.auth_service.consumer;

import com.josephhieu.auth_service.config.RabbitMQConfig;
import com.josephhieu.auth_service.dto.event.UserDeleteEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class UserDeleteDlqConsumer {

    @RabbitListener(queues = RabbitMQConfig.USER_DELETE_DLQ)
    public void consume(UserDeleteEvent event) {

        log.error("""
            ====================
            DELETE DLQ
            USER ID: {}
            USERNAME: {}
            ====================
            """,
                event.userId(),
                event.username()
        );
    }
}
