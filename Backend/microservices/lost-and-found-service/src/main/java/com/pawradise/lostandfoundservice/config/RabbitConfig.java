package com.pawradise.lostandfoundservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pawradise.events";

    public static final String ROUTING_KEY_RESCUE_REFERRAL = "lostfound.rescue.requested";
    public static final String ROUTING_KEY_HOTZONE = "lostfound.lostpet.hotzone";

    public static final String QUEUE_ADOPTION_COMPLETED = "lostfound.adoption-completed";
    public static final String ROUTING_KEY_ADOPTION_COMPLETED = "adoption.completed";

    @Bean
    TopicExchange pawradiseExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue adoptionCompletedQueue() {
        return QueueBuilder.durable(QUEUE_ADOPTION_COMPLETED).build();
    }

    @Bean
    Binding adoptionCompletedBinding(Queue adoptionCompletedQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(adoptionCompletedQueue).to(pawradiseExchange).with(ROUTING_KEY_ADOPTION_COMPLETED);
    }

    // INFERRED: deserialize into the listener's parameter type, not the producer's __TypeId__ header
    @Bean
    MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        DefaultJacksonJavaTypeMapper mapper = new DefaultJacksonJavaTypeMapper();
        mapper.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        mapper.setTrustedPackages("*");
        converter.setJavaTypeMapper(mapper);
        return converter;
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory cf, MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(cf);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }
}
