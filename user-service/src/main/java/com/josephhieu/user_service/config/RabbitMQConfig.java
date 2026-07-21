package com.josephhieu.user_service.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String USER_REGISTER_EXCHANGE = "user.register.exchange";

    public static final String USER_REGISTER_QUEUE = "user.register.queue";
    public static final String USER_DELETE_QUEUE = "user.delete.queue";

    public static final String USER_REGISTER_ROUTING_KEY = "user.register.routing.key";
    public static final String USER_DELETE_ROUTING_KEY = "user.delete.routing.key";

    public static final String USER_REGISTER_RETRY_QUEUE = "user.register.retry.queue";
    public static final String USER_REGISTER_DLQ = "user.register.dlq";
    public static final String USER_REGISTER_RETRY_ROUTING_KEY = "user.register.retry.routing.key";
    public static final String USER_REGISTER_DLQ_ROUTING_KEY = "user.register.dlq.routing.key";

    public static final String USER_DELETE_RETRY_QUEUE = "user.delete.retry.queue";
    public static final String USER_DELETE_DLQ = "user.delete.dlq";
    public static final String USER_DELETE_RETRY_ROUTING_KEY = "user.delete.retry.routing.key";
    public static final String USER_DELETE_DLQ_ROUTING_KEY = "user.delete.dlq.routing.key";

    @Bean
    public TopicExchange userRegisterExchange() {
        return new TopicExchange(USER_REGISTER_EXCHANGE);
    }

    @Bean
    public Queue userRegisterQueue() {
        return QueueBuilder.durable(USER_REGISTER_QUEUE)
                .deadLetterExchange(USER_REGISTER_EXCHANGE)
                .deadLetterRoutingKey(USER_REGISTER_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue userDeleteQueue() {
        return QueueBuilder.durable(USER_DELETE_QUEUE)
                .deadLetterExchange(USER_REGISTER_EXCHANGE)
                .deadLetterRoutingKey(USER_DELETE_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue userRegisterRetryQueue() {

        return QueueBuilder
                .durable(USER_REGISTER_RETRY_QUEUE)
                .deadLetterExchange(USER_REGISTER_EXCHANGE)
                .deadLetterRoutingKey(USER_REGISTER_ROUTING_KEY)
                .ttl(30000)
                .build();
    }

    @Bean
    public Queue userRegisterDlq() {

        return QueueBuilder
                .durable(USER_REGISTER_DLQ)
                .build();
    }

    @Bean
    public Queue userDeleteRetryQueue() {

        return QueueBuilder
                .durable(USER_DELETE_RETRY_QUEUE)
                .ttl(30000)
                .deadLetterExchange(USER_REGISTER_EXCHANGE)
                .deadLetterRoutingKey(USER_DELETE_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue userDeleteDlq() {

        return QueueBuilder.durable(USER_DELETE_DLQ).build();
    }

    @Bean
    public Binding bindingUserRegister() {
        return BindingBuilder
                .bind(userRegisterQueue())
                .to(userRegisterExchange())
                .with(USER_REGISTER_ROUTING_KEY);
    }

    @Bean
    public Binding bindingUserDelete() {
        return BindingBuilder
                .bind(userDeleteQueue())
                .to(userRegisterExchange())
                .with(USER_DELETE_ROUTING_KEY);
    }

    @Bean
    public Binding bindingRetryQueue() {

        return BindingBuilder
                .bind(userRegisterRetryQueue())
                .to(userRegisterExchange())
                .with(USER_REGISTER_RETRY_ROUTING_KEY);
    }

    @Bean
    public Binding bindingDlq() {

        return BindingBuilder
                .bind(userRegisterDlq())
                .to(userRegisterExchange())
                .with(USER_REGISTER_DLQ_ROUTING_KEY);
    }

    @Bean
    public Binding bindingDeleteRetryQueue() {

        return BindingBuilder
                .bind(userDeleteRetryQueue())
                .to(userRegisterExchange())
                .with(USER_DELETE_RETRY_ROUTING_KEY);
    }

    @Bean
    public Binding bindingDeleteDlq() {

        return BindingBuilder
                .bind(userDeleteDlq())
                .to(userRegisterExchange())
                .with(USER_DELETE_DLQ_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}