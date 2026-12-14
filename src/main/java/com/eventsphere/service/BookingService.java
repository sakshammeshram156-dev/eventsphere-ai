package com.eventsphere.service;

import com.eventsphere.dto.BookingDtos.CreateBookingRequest;
import com.eventsphere.model.Booking;
import com.eventsphere.model.Event;
import com.eventsphere.model.SeatTier;
import com.eventsphere.model.User;
import com.eventsphere.repository.BookingRepository;
import com.eventsphere.repository.EventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final EventRepository eventRepository;

    public BookingService(BookingRepository bookingRepository, EventRepository eventRepository) {
        this.bookingRepository = bookingRepository;
        this.eventRepository = eventRepository;
    }

    public Booking createBooking(CreateBookingRequest req, User user) {
        Event event = eventRepository.findById(req.getEventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));

        if (!event.isTicketsAvailable() || event.getTotalRemainingSeats() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Direct tickets are unavailable here. Please use the official external booking link.");
        }

        SeatTier tier = event.getSeatTiers().stream()
                .filter(t -> t.getName().equalsIgnoreCase(req.getSeatTier()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected seat tier not found."));

        if (tier.getRemainingSeats() < req.getQuantity()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only " + tier.getRemainingSeats() + " seat(s) left in " + tier.getName() + ".");
        }

        int startSeat = tier.getBookedSeats() + 1;
        String prefix = tier.getName().substring(0, 1).toUpperCase();
        List<String> assignedSeats = new ArrayList<>();
        for (int i = 0; i < req.getQuantity(); i++) {
            assignedSeats.add(prefix + "-" + (startSeat + i));
        }

        tier.setBookedSeats(tier.getBookedSeats() + req.getQuantity());
        if (event.getTotalRemainingSeats() == 0) {
            event.setTicketsAvailable(false);
        }
        eventRepository.save(event);

        Booking booking = new Booking();
        booking.setBookingCode("EVT-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        booking.setEventId(event.getId());
        booking.setEventTitle(event.getTitle());
        booking.setVenue(event.getVenue());
        booking.setCity(event.getCity());
        booking.setEventDateTime(event.getEventDateTime());
        booking.setUserId(user.getId());
        booking.setUserName(user.getName());
        booking.setUserEmail(user.getEmail());
        booking.setSeatTier(tier.getName());
        booking.setSeatNumbers(assignedSeats);
        booking.setQuantity(req.getQuantity());

        double quantitySubtotal = roundCurrency(tier.getPrice() * req.getQuantity());
        double platformFeePercent = event.getPlatformFeePercent();
        double gstPercent = event.getGstPercent();
        double platformFee = roundCurrency(quantitySubtotal * platformFeePercent / 100.0);
        double gstAmount = roundCurrency(platformFee * gstPercent / 100.0);
        double totalAmount = roundCurrency(quantitySubtotal + platformFee + gstAmount);

        booking.setQuantitySubtotal(quantitySubtotal);
        booking.setPlatformFee(platformFee);
        booking.setGstAmount(gstAmount);
        booking.setPlatformFeePercent(platformFeePercent);
        booking.setGstPercent(gstPercent);
        booking.setTotalAmount(totalAmount);
        booking.setStatus("CONFIRMED");

        return bookingRepository.save(booking);
    }

    public List<Booking> listUserBookings(String userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Booking cancelBooking(String bookingId, User user) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));

        if (!booking.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own bookings.");
        }
        if ("CANCELLED".equals(booking.getStatus())) {
            return booking;
        }

        booking.setStatus("CANCELLED");
        bookingRepository.save(booking);

        eventRepository.findById(booking.getEventId()).ifPresent(event -> {
            event.getSeatTiers().stream()
                    .filter(t -> t.getName().equalsIgnoreCase(booking.getSeatTier()))
                    .findFirst()
                    .ifPresent(tier -> {
                        tier.setBookedSeats(Math.max(0, tier.getBookedSeats() - booking.getQuantity()));
                        event.setTicketsAvailable(true);
                    });
            eventRepository.save(event);
        });

        return booking;
    }

    private double roundCurrency(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }
}
