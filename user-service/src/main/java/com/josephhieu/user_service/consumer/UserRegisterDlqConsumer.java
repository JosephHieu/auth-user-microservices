package com.josephhieu.user_service.consumer;

import com.josephhieu.user_service.config.RabbitMQConfig;
import com.josephhieu.user_service.dto.event.UserRegisterEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class UserRegisterDlqConsumer {

    @RabbitListener(queues = RabbitMQConfig.USER_REGISTER_DLQ)
    public void consume(UserRegisterEvent event) {
        log.error("""
                =====================================
                DEAD LETTER MESSAGE
                USER ID: {}
                USERNAME: {}
                =====================================
                """,
                event.userId(),
                event.username()
        );
    }
}
