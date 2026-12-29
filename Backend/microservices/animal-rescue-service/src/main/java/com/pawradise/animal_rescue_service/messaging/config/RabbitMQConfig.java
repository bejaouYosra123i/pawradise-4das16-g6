package com.pawradise.animal_rescue_service.messaging.config;

import com.pawradise.animal_rescue_service.messaging.event.AdoptionCompletedEvent;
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

import java.util.Map;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "pawradise.events";

    // Routing keys publiees par animal-rescue-service
    public static final String ROUTING_KEY_MISSION_COMPLETED = "rescue.mission.completed";
    public static final String ROUTING_KEY_ANIMAL_READY_FOR_ADOPTION = "rescue.animal.ready-for-adoption";

    // Queues destinees aux evenements emis (permettent aussi l'inspection dans RabbitMQ UI)
    public static final String QUEUE_VETCARE_MISSION_COMPLETED = "vetcare.rescue-mission-completed";
    public static final String QUEUE_ADOPTION_ANIMAL_READY = "adoption.animal-ready-for-adoption";

    // Queues et routing keys consommees par animal-rescue-service
    public static final String QUEUE_ADOPTION_COMPLETED = "animal-rescue.adoption-completed";
    public static final String ROUTING_KEY_ADOPTION_COMPLETED = "adoption.completed";

    public static final String QUEUE_RESCUE_REFERRAL_REQUESTED = "animal-rescue.rescue-referral-requested";
    public static final String ROUTING_KEY_RESCUE_REFERRAL_REQUESTED = "lostfound.rescue.requested";

    @Bean
    public TopicExchange pawradiseExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue vetcareMissionCompletedQueue() {
        return QueueBuilder.durable(QUEUE_VETCARE_MISSION_COMPLETED).build();
    }

    @Bean
    public Binding vetcareMissionCompletedBinding(
            Queue vetcareMissionCompletedQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(vetcareMissionCompletedQueue)
                .to(pawradiseExchange)
                .with(ROUTING_KEY_MISSION_COMPLETED);
    }

    @Bean
    public Queue adoptionAnimalReadyQueue() {
        return QueueBuilder.durable(QUEUE_ADOPTION_ANIMAL_READY).build();
    }

    @Bean
    public Binding adoptionAnimalReadyBinding(
            Queue adoptionAnimalReadyQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(adoptionAnimalReadyQueue)
                .to(pawradiseExchange)
                .with(ROUTING_KEY_ANIMAL_READY_FOR_ADOPTION);
    }

    @Bean
    public Queue adoptionCompletedQueue() {
        return QueueBuilder.durable(QUEUE_ADOPTION_COMPLETED).build();
    }

    @Bean
    public Binding adoptionCompletedBinding(
            Queue adoptionCompletedQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(adoptionCompletedQueue)
                .to(pawradiseExchange)
                .with(ROUTING_KEY_ADOPTION_COMPLETED);
    }

    @Bean
    public Queue rescueReferralRequestedQueue() {
        return QueueBuilder.durable(QUEUE_RESCUE_REFERRAL_REQUESTED).build();
    }

    @Bean
    public Binding rescueReferralRequestedBinding(
            Queue rescueReferralRequestedQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(rescueReferralRequestedQueue)
                .to(pawradiseExchange)
                .with(ROUTING_KEY_RESCUE_REFERRAL_REQUESTED);
    }

    public static final String HOTZONE_QUEUE = "animal-rescue.lostpet-hotzone";

    @Bean
    public Queue hotzoneQueue() {
        return QueueBuilder.durable(HOTZONE_QUEUE).build();
    }

    @Bean
    public Binding hotzoneBinding(Queue hotzoneQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(hotzoneQueue).to(pawradiseExchange).with("lostfound.lostpet.hotzone");
    }

    @Bean
    public MessageConverter messageConverter() {
        DefaultJacksonJavaTypeMapper typeMapper = new DefaultJacksonJavaTypeMapper();
        typeMapper.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.addTrustedPackages("*");
        typeMapper.setIdClassMapping(Map.of(
                "tn.esprit.adoption.event.AdoptionCompletedEvent", AdoptionCompletedEvent.class
        ));

        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter();
        converter.setJavaTypeMapper(typeMapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
