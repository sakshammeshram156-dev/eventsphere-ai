package com.eventsphere.controller;

import com.eventsphere.dto.BookingDtos.CreateBookingRequest;
import com.eventsphere.model.Booking;
import com.eventsphere.model.User;
import com.eventsphere.service.AuthService;
import com.eventsphere.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final AuthService authService;

    public BookingController(BookingService bookingService, AuthService authService) {
        this.bookingService = bookingService;
        this.authService = authService;
    }

    @PostMapping
    public Booking createBooking(@Valid @RequestBody CreateBookingRequest req) {
        User user = authService.getCurrentUserOrThrow();
        return bookingService.createBooking(req, user);
    }

    @GetMapping("/my")
    public List<Booking> myBookings() {
        User user = authService.getCurrentUserOrThrow();
        return bookingService.listUserBookings(user.getId());
    }

    @PostMapping("/{id}/cancel")
    public Booking cancelBooking(@PathVariable String id) {
        User user = authService.getCurrentUserOrThrow();
        return bookingService.cancelBooking(id, user);
    }
}
