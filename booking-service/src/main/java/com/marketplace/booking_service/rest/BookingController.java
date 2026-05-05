package com.marketplace.booking_service.rest;

import com.marketplace.booking_service.model.Booking;
import com.marketplace.booking_service.service.BookingService;
import jakarta.websocket.server.PathParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class  BookingController {

    @Autowired
    private BookingService bookingService;

    @PostMapping
    public ResponseEntity<Booking> makeBooking(@RequestBody Booking booking) {
        return ResponseEntity.ok(bookingService.makeBooking(booking));
    }


    @GetMapping
    public ResponseEntity<List<Booking>> getAll() { // all bookings (admin)
        return ResponseEntity.ok(bookingService.getAll());
    }


    @GetMapping("/customer/{id}") // customer booking history
    public ResponseEntity<List<Booking>> getByCustomer(@PathParam("id") Long id) {
        return ResponseEntity.ok(bookingService.getByCustomer(id));
    }


    @GetMapping("/provider/{id}")  // provider booking history
    public ResponseEntity<List<Booking>> getByProvider(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getByProvider(id));
    }
}