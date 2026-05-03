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

    // User service base URL
    private final String USER_SERVICE = "http://localhost:8080/user-service/api";

    // Offer service base URL
    private final String OFFER_SERVICE = "http://localhost:8080/offer-service/api";

    public Booking makeBooking(Booking bookingRequest) {

        // Step 1 — Try to deduct from wallet
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        String deductBody = "{\"amount\":" + bookingRequest.getAmount() + "}";
        HttpEntity<String> deductRequest = new HttpEntity<>(deductBody, headers);

        ResponseEntity<Map> deductResponse = restTemplate.exchange(
                USER_SERVICE + "/users/" + bookingRequest.getCustomerId() + "/wallet/deduct",
                HttpMethod.PUT, deductRequest, Map.class
        );

        // Step 2 — If deduction failed, reject booking
        if (deductResponse.getStatusCode() != HttpStatus.OK) {
            bookingRequest.setStatus("REJECTED");
            Booking saved = bookingRepo.save(bookingRequest);

            // Notify customer of rejection
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.CUSTOMER_KEY,
                    "BOOKING_REJECTED:customerId=" + bookingRequest.getCustomerId()
                            + ":reason=Insufficient balance"
            );

            return saved;
        }

        // Step 3 — Confirm booking
        bookingRequest.setStatus("CONFIRMED");
        Booking saved = bookingRepo.save(bookingRequest);

        // Step 4 — Mark offer as completed
        String completeBody = "{\"customerName\":\"" + bookingRequest.getCustomerName()
                + "\",\"customerId\":" + bookingRequest.getCustomerId() + "}";
        HttpEntity<String> completeRequest = new HttpEntity<>(completeBody, headers);
        restTemplate.exchange(
                OFFER_SERVICE + "/offers/" + bookingRequest.getOfferId() + "/complete",
                HttpMethod.PUT,
                completeRequest,
                Map.class
        );

        // Step 5 — Notify customer asynchronously via RabbitMQ
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.CUSTOMER_KEY,
                "BOOKING_CONFIRMED:bookingId=" + saved.getId()
                        + ":customerId=" + saved.getCustomerId()
                        + ":amount=" + saved.getAmount()
        );

        // Step 6 — Notify provider asynchronously via RabbitMQ
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.PROVIDER_KEY,
                "BOOKING_CONFIRMED:bookingId=" + saved.getId()
                        + ":providerId=" + saved.getProviderId()
                        + ":customerName=" + saved.getCustomerName()
        );

        return saved;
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