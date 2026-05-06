package com.marketplace.notification.messaging;

import com.marketplace.notification.model.Notification;
import com.marketplace.notification.repository.NotificationRepository;
import com.rabbitmq.client.*;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

@Singleton
@Startup
public class RabbitMQConsumer {

    private static final String EXCHANGE = "booking.exchange";
    private static final String CUSTOMER_QUEUE = "customer.notifications";
    private static final String PROVIDER_QUEUE = "provider.notifications";
    private static final String CUSTOMER_KEY = "notification.customer";
    private static final String PROVIDER_KEY = "notification.provider";

    private final NotificationRepository repo = new NotificationRepository();

    @PostConstruct
    public void startListening() {
        try {
            ConnectionFactory factory = new ConnectionFactory();
            factory.setHost("localhost");
            factory.setPort(5672);
            factory.setUsername("guest");
            factory.setPassword("guest");

            Connection connection = factory.newConnection();

            // Setup customer channel
            Channel customerChannel = connection.createChannel();
            customerChannel.exchangeDeclare(EXCHANGE, "topic", true);
            customerChannel.queueDeclare(CUSTOMER_QUEUE, true, false, false, null);
            customerChannel.queueBind(CUSTOMER_QUEUE, EXCHANGE, CUSTOMER_KEY);

            // Setup provider channel
            Channel providerChannel = connection.createChannel();
            providerChannel.queueDeclare(PROVIDER_QUEUE, true, false, false, null);
            providerChannel.queueBind(PROVIDER_QUEUE, EXCHANGE, PROVIDER_KEY);

            // Listen to customer queue
            customerChannel.basicConsume(CUSTOMER_QUEUE, true, (tag, delivery) -> {
                String message = new String(delivery.getBody(), StandardCharsets.UTF_8);
                System.out.println("Customer notification received: " + message);
                saveNotification(message, "CUSTOMER");
            }, tag -> {});

            // Listen to provider queue
            providerChannel.basicConsume(PROVIDER_QUEUE, true, (tag, delivery) -> {
                String message = new String(delivery.getBody(), StandardCharsets.UTF_8);
                System.out.println("Provider notification received: " + message);
                saveNotification(message, "PROVIDER");
            }, tag -> {});

            System.out.println("RabbitMQ Consumer started successfully");

        } catch (IOException | TimeoutException e) {
            System.err.println("Failed to connect to RabbitMQ: " + e.getMessage());
        }
    }

    private void saveNotification(String message, String userType) {
        try {
            Notification notification = new Notification();
            notification.setMessage(message);
            notification.setUserType(userType);

            // Parse userId from msg
            // Message format: "BOOKING_CONFIRMED:bookingId=1:customerId=2:amount=80.0"
            if (message.contains("customerId=")) {
                String[] parts = message.split(":");
                for (String part : parts) {
                    if (part.startsWith("customerId=")) {
                        notification.setUserId(Long.parseLong(part.split("=")[1]));
                    }
                }
            } else if (message.contains("providerId=")) {
                String[] parts = message.split(":");
                for (String part : parts) {
                    if (part.startsWith("providerId=")) {
                        notification.setUserId(Long.parseLong(part.split("=")[1]));
                    }
                }
            }

            // Determine notification type
            if (message.startsWith("BOOKING_CONFIRMED")) {
                notification.setType("BOOKING_CONFIRMED");
            } else if (message.startsWith("BOOKING_REJECTED")) {
                notification.setType("BOOKING_REJECTED");
            } else {
                notification.setType("GENERAL");
            }

            repo.save(notification);
        } catch (Exception e) {
            System.err.println("Failed to save notification: " + e.getMessage());
        }
    }
}