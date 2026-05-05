package com.marketplace.booking_service.service;

import com.marketplace.booking_service.config.RabbitMQConfig;
import com.marketplace.booking_service.model.Booking;
import com.marketplace.booking_service.repository.BookingRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;
import java.util.List;
import java.util.Map;

@Service
public class BookingService {

    @Autowired
    private BookingRepository bookingRepo;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RestTemplate restTemplate;

    private final String USER_SERVICE = "http://localhost:8080/user-service/api";
    private final String OFFER_SERVICE = "http://localhost:8080/offer-service/api";
    private final String NOTIFICATION_SERVICE = "http://localhost:8080/notification-service/api";

    public Booking makeBooking(Booking bookingRequest) {

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);


        // check if offer is available first
        try {
            ResponseEntity<Map> offerResponse = restTemplate.exchange(
                    OFFER_SERVICE + "/offers/" + bookingRequest.getOfferId(),
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );

            Map offerData = offerResponse.getBody();
            String status = (String) offerData.get("status");

            if (!"ACTIVE".equals(status)) {
                // Offer is not available — reject immediately
                bookingRequest.setStatus("REJECTED");
                Booking saved = bookingRepo.save(bookingRequest);

                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EXCHANGE,
                        RabbitMQConfig.CUSTOMER_KEY,
                        "BOOKING_REJECTED:customerId=" + bookingRequest.getCustomerId()
                                + ":reason=Service no longer available"
                );

                sendNotification(
                        bookingRequest.getCustomerId(),
                        "CUSTOMER",
                        "BOOKING_REJECTED",
                        "Booking rejected — this service is no longer available."
                );

                return saved;
            }

        } catch (Exception e) {
            // Offer not found
            bookingRequest.setStatus("REJECTED");
            Booking saved = bookingRepo.save(bookingRequest);

            sendNotification(
                    bookingRequest.getCustomerId(),
                    "CUSTOMER",
                    "BOOKING_REJECTED",
                    "Booking rejected — offer not found."
            );

            return saved;
        }

        //try deducting from wallet
        String deductBody = "{\"amount\":" + bookingRequest.getAmount() + "}";
        HttpEntity<String> deductRequest = new HttpEntity<>(deductBody, headers);

        ResponseEntity<Map> deductResponse;
        try {
            deductResponse = restTemplate.exchange(
                    USER_SERVICE + "/users/" + bookingRequest.getCustomerId() + "/wallet/deduct",
                    HttpMethod.PUT,
                    deductRequest,
                    Map.class
            );
        } catch (Exception e) {
            // deduction failed due to insufficient balance
            bookingRequest.setStatus("REJECTED");
            Booking saved = bookingRepo.save(bookingRequest);

            // Notify customer of rejection via RabbitMQ (async)
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.CUSTOMER_KEY,
                    "BOOKING_REJECTED:customerId=" + bookingRequest.getCustomerId()
            );

            sendNotification(
                    bookingRequest.getCustomerId(),
                    "CUSTOMER",
                    "BOOKING_REJECTED",
                    "Booking rejected: insufficient balance. No money was deducted"
            );

            return saved;
        }

        // try confirming the booking, if failed then rollback
        try {
            bookingRequest.setStatus("CONFIRMED");
            Booking saved = bookingRepo.save(bookingRequest);

            //offer is completed
            try {
                String completeBody = "{\"customerName\":\"" + bookingRequest.getCustomerName()
                        + "\",\"customerId\":" + bookingRequest.getCustomerId() + "}";
                HttpEntity<String> completeRequest = new HttpEntity<>(completeBody, headers);
                restTemplate.exchange(
                        OFFER_SERVICE + "/offers/" + bookingRequest.getOfferId() + "/complete",
                        HttpMethod.PUT,
                        completeRequest,
                        Map.class
                );
            } catch (Exception e) {
                System.err.println("Warning: Could not mark offer as completed: " + e.getMessage());
            }

            // send async confirmation via RabbitMQ
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.CUSTOMER_KEY,
                    "BOOKING_CONFIRMED:bookingId=" + saved.getId()
                            + ":customerId=" + saved.getCustomerId()
                            + ":amount=" + saved.getAmount()
            );

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.PROVIDER_KEY,
                    "BOOKING_CONFIRMED:bookingId=" + saved.getId()
                            + ":providerId=" + saved.getProviderId()
                            + ":customerName=" + saved.getCustomerName()
            );

            // Store notifications
            sendNotification(
                    saved.getCustomerId(),
                    "CUSTOMER",
                    "BOOKING_CONFIRMED",
                    "Your booking #" + saved.getId()
                            + " is confirmed. Amount deducted: $" + saved.getAmount()
            );

            sendNotification(
                    saved.getProviderId(),
                    "PROVIDER",
                    "BOOKING_CONFIRMED",
                    "New booking #" + saved.getId()
                            + " from customer: " + saved.getCustomerName()
                            + " on " + saved.getServiceDate()
            );

            return saved;

        } catch (Exception e) {
            // ROLLBACK: deduction happened but booking save failed
            System.err.println("Booking failed after deduction, initiating rollback: " + e.getMessage());

            try {
                String refundBody = "{\"amount\":" + bookingRequest.getAmount() + "}";
                HttpEntity<String> refundRequest = new HttpEntity<>(refundBody, headers);
                restTemplate.exchange(
                        USER_SERVICE + "/users/" + bookingRequest.getCustomerId() + "/wallet/refund",
                        HttpMethod.PUT,
                        refundRequest,
                        Map.class
                );
                System.out.println("Rollback successful — $" + bookingRequest.getAmount() + " refunded");
            } catch (Exception refundEx) {
                System.err.println("CRITICAL: Refund failed: " + refundEx.getMessage());
            }

            bookingRequest.setStatus("REJECTED");
            Booking saved = bookingRepo.save(bookingRequest);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.CUSTOMER_KEY,
                    "BOOKING_REJECTED:customerId=" + bookingRequest.getCustomerId()
                            + ":reason=System error, amount refunded"
            );

            sendNotification(
                    bookingRequest.getCustomerId(),
                    "CUSTOMER",
                    "BOOKING_REJECTED",
                    "Booking failed due to a system error. $"
                            + bookingRequest.getAmount() + " has been refunded to your wallet."
            );

            return saved;
        }
    }

    //helper methods
    private void sendNotification(Long userId, String userType, String type, String message) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        String body = String.format(
                "{\"userId\":%d,\"userType\":\"%s\",\"type\":\"%s\",\"message\":\"%s\"}",
                userId, userType, type, message
        );

        HttpEntity<String> request = new HttpEntity<>(body, headers);
        try {
            restTemplate.exchange(
                    NOTIFICATION_SERVICE + "/notifications",
                    HttpMethod.POST,
                    request,
                    Map.class
            );
        } catch (Exception e) {
            System.err.println("Failed to send notification: " + e.getMessage());
        }
    }


    public List<Booking> getByCustomer(Long customerId) {
        return bookingRepo.findByCustomerId(customerId);
    }

    public List<Booking> getByProvider(Long providerId) {
        return bookingRepo.findByProviderId(providerId);
    }

    public List<Booking> getAll() {
        return bookingRepo.findAll();
    }
}