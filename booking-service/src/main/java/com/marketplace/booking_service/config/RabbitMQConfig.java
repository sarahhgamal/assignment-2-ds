package com.marketplace.booking_service.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


public class RabbitMQConfig {

    public static final String CUSTOMER_QUEUE = "customer.notifications";
    public static final String PROVIDER_QUEUE = "provider.notifications";

    public static final String EXCHANGE = "booking.exchange";

    public static final String CUSTOMER_KEY = "notification.customer";
    public static final String PROVIDER_KEY = "notification.provider";

    @Bean
    public Queue customerQueue() {
        return new Queue(CUSTOMER_QUEUE, true);
    }

    @Bean
    public Queue providerQueue() {
        return new Queue(PROVIDER_QUEUE, true);
    }

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Binding customerBinding(Queue customerQueue, TopicExchange exchange) {
        return BindingBuilder.bind(customerQueue).to(exchange).with(CUSTOMER_KEY);
    }

    @Bean
    public Binding providerBinding(Queue providerQueue, TopicExchange exchange) {
        return BindingBuilder.bind(providerQueue).to(exchange).with(PROVIDER_KEY);
    }

}
