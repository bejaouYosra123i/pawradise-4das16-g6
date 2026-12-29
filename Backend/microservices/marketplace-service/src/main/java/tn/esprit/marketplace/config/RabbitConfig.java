package tn.esprit.marketplace.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    public static final String EXCHANGE = "pawradise.events";
    public static final String QUEUE = "marketplace.adoption-completed";
    public static final String ROUTING_KEY = "adoption.completed";

    public static final String STOCK_LOW_QUEUE = "marketplace.stock-low";
    public static final String STOCK_LOW_ROUTING_KEY = "stock.low";

    public static final String ORDER_DELIVERED_QUEUE = "donation.order-delivered";
    public static final String ORDER_DELIVERED_ROUTING_KEY = "order.delivered";

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue adoptionCompletedQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding adoptionCompletedBinding(Queue adoptionCompletedQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(adoptionCompletedQueue).to(eventsExchange).with(ROUTING_KEY);
    }

    @Bean
    public Queue stockLowQueue() {
        return QueueBuilder.durable(STOCK_LOW_QUEUE).build();
    }

    @Bean
    public Binding stockLowBinding(Queue stockLowQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(stockLowQueue).to(eventsExchange).with(STOCK_LOW_ROUTING_KEY);
    }

    @Bean
    public Queue orderDeliveredQueue() {
        return QueueBuilder.durable(ORDER_DELIVERED_QUEUE).build();
    }

    @Bean
    public Binding orderDeliveredBinding(Queue orderDeliveredQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(orderDeliveredQueue).to(eventsExchange).with(ORDER_DELIVERED_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}