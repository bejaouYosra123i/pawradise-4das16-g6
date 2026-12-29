package com.pawradise.vetcare.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pawradise.events";

    public static final String ADOPTION_QUEUE = "vetcare.adoption-completed";
    public static final String KEY_ADOPTION_COMPLETED = "adoption.completed";
    public static final String MISSION_QUEUE = "vetcare.rescue-mission-completed";
    public static final String KEY_MISSION_COMPLETED = "rescue.mission.completed";

    public static final String VACCINATION_ADDED_QUEUE = "vetcare.vaccination-added";
    public static final String KEY_VACCINATION_ADDED = "vetcare.vaccination.added";

    public static final String VACCINE_DUE_QUEUE = "vetcare.vaccine-due";
    public static final String KEY_VACCINE_DUE = "vetcare.vaccine.due";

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
    public Queue missionCompletedQueue() {
        return QueueBuilder.durable(MISSION_QUEUE).build();
    }

    @Bean
    public Binding missionCompletedBinding(Queue missionCompletedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(missionCompletedQueue).to(eventsExchange).with(KEY_MISSION_COMPLETED);
    }

    @Bean
    public Queue vaccinationAddedQueue() {
        return QueueBuilder.durable(VACCINATION_ADDED_QUEUE).build();
    }

    @Bean
    public Binding vaccinationAddedBinding(Queue vaccinationAddedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(vaccinationAddedQueue).to(eventsExchange).with(KEY_VACCINATION_ADDED);
    }

    @Bean
    public Queue vaccineDueQueue() {
        return QueueBuilder.durable(VACCINE_DUE_QUEUE).build();
    }

    @Bean
    public Binding vaccineDueBinding(Queue vaccineDueQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(vaccineDueQueue).to(eventsExchange).with(KEY_VACCINE_DUE);
    }

    // INFERRED: deserialize into the listener parameter type instead of producer's __TypeId__ header
    @Bean
    public MessageConverter jsonMessageConverter() {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        DefaultJacksonJavaTypeMapper mapper = new DefaultJacksonJavaTypeMapper();
        mapper.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        mapper.setTrustedPackages("*");
        converter.setJavaTypeMapper(mapper);
        return converter;
    }
}
