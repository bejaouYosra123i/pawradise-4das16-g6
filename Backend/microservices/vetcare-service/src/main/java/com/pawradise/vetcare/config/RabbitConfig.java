package com.pawradise.vetcare.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pawradise.events";

    public static final String ADOPTION_QUEUE = "vetcare.adoption-completed";
    public static final String KEY_ADOPTION_COMPLETED = "adoption.completed";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue adoptionCompletedQueue() {
        return QueueBuilder.durable(ADOPTION_QUEUE).build();
    }

    @Bean
    public Binding adoptionCompletedBinding(Queue adoptionCompletedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(adoptionCompletedQueue).to(eventsExchange).with(KEY_ADOPTION_COMPLETED);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
