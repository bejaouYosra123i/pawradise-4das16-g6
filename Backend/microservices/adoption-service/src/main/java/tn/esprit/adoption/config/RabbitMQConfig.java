package tn.esprit.adoption.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "pawradise.events";

    // Publication (inchangée)
    public static final String ROUTING_KEY_ADOPTION_COMPLETED = "adoption.completed";

    // Consommation : Animal Rescue -> Adoption
    public static final String QUEUE_ANIMAL_READY = "adoption.animal-ready-for-adoption";
    public static final String ROUTING_KEY_ANIMAL_READY = "rescue.animal.ready-for-adoption";

    @Bean
    public TopicExchange pawradiseExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue animalReadyQueue() {
        return new Queue(QUEUE_ANIMAL_READY, true);
    }

    @Bean
    public Binding animalReadyBinding(Queue animalReadyQueue, TopicExchange pawradiseExchange) {
        return BindingBuilder.bind(animalReadyQueue).to(pawradiseExchange).with(ROUTING_KEY_ANIMAL_READY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}