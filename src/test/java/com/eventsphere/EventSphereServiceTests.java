package com.eventsphere;

import com.eventsphere.dto.AnalysisDtos.AnalyzeRequest;
import com.eventsphere.dto.BookingDtos.CreateBookingRequest;
import com.eventsphere.dto.EventDtos.LiveCrowdUpdateRequest;
import com.eventsphere.model.Booking;
import com.eventsphere.model.Event;
import com.eventsphere.model.EventAnalysis;
import com.eventsphere.model.SeatTier;
import com.eventsphere.model.User;
import com.eventsphere.repository.BookingRepository;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.service.AnalysisService;
import com.eventsphere.service.BookingService;
import com.eventsphere.service.EventService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EventSphereServiceTests {

    @Test
    void basicAnalysisGeneratesCrowdPopularityAndSeatSuggestion() {
        EventRepository eventRepo = mock(EventRepository.class);
        AnalysisService analysisService = new AnalysisService(eventRepo, new ObjectMapper());

        Event external = new Event();
        external.setTitle("Mega Stadium Tour");
        external.setCategory("Music");
        external.setCity("Mumbai");
        external.setVenue("DY Patil Stadium");
        external.setVenueCapacity(50000);
        external.setEventDateTime("2026-12-29 19:00");
        external.setPopularEvent(true);
        external.setTicketsAvailable(false);
        external.setExternalBookingUrl("https://in.bookmyshow.com");

        AnalyzeRequest req = new AnalyzeRequest();
        req.setSeatPreference("LOW_CROWD");
        req.setGroupSize(2);

        EventAnalysis analysis = analysisService.buildBasicAnalysis(external, req);

        assertEquals("BASIC_ENGINE", analysis.getSource());
        assertTrue(analysis.getPredictedOccupancyPercent() > 0);
        assertEquals(5, analysis.getHourlyTimeline().size());
        assertTrue(analysis.getPopularityScore() >= 70);
        assertNotNull(analysis.getRecommendedTier());
        assertFalse(analysis.getSuggestedSeatCodes().isEmpty());
    }

    @Test
    void organizerCanToggleLiveAndCrowdPercentOnlyOnOwnEvent() {
        EventRepository eventRepo = mock(EventRepository.class);
        when(eventRepo.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        AnalysisService analysisService = new AnalysisService(eventRepo, new ObjectMapper());
        EventService eventService = new EventService(eventRepo, analysisService);

        User owner = new User("Aarav", "org@test.com", "hash", "ADMIN");
        owner.setId("org-1");
        User other = new User("Other", "other@test.com", "hash", "ADMIN");
        other.setId("org-2");

        Event ev = new Event();
        ev.setId("e1");
        ev.setTitle("Local Concert");
        ev.setCategory("Music");
        ev.setCity("Pune");
        ev.setVenue("Arena");
        ev.setVenueCapacity(500);
        ev.setOrganizerId("org-1");

        when(eventRepo.findById("e1")).thenReturn(Optional.of(ev));

        LiveCrowdUpdateRequest req = new LiveCrowdUpdateRequest();
        req.setLive(true);
        req.setCrowdPercent(88);

        Event updated = eventService.updateLiveCrowd("e1", req, owner);
        assertTrue(updated.isLive());
        assertEquals(88, updated.getLiveCrowdPercent());
        assertEquals(88, updated.getCachedAnalysis().getPredictedOccupancyPercent());
        assertEquals("PEAK", updated.getCachedAnalysis().getCrowdLevel());
        assertEquals("ORGANIZER_LIVE", updated.getCachedAnalysis().getSource());

        assertThrows(ResponseStatusException.class,
                () -> eventService.updateLiveCrowd("e1", req, other));
    }

    @Test
    void bookingDecrementsSeatsAndBlocksExternalOnlyEvents() {
        BookingRepository bookingRepo = mock(BookingRepository.class);
        EventRepository eventRepo = mock(EventRepository.class);
        when(bookingRepo.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(eventRepo.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingService bookingService = new BookingService(bookingRepo, eventRepo);

        User user = new User("Riya", "riya@test.com", "hash", "USER");
        user.setId("u1");

        Event bookable = new Event();
        bookable.setId("e1");
        bookable.setTitle("Indie Night");
        bookable.setVenue("Club X");
        bookable.setCity("Pune");
        bookable.setEventDateTime("2026-12-20 20:00");
        bookable.setTicketsAvailable(true);
        bookable.setSeatTiers(List.of(new SeatTier("Club Deck", 1000, 10, 0, "Center", "MODERATE")));

        when(eventRepo.findById("e1")).thenReturn(Optional.of(bookable));

        CreateBookingRequest req = new CreateBookingRequest();
        req.setEventId("e1");
        req.setSeatTier("Club Deck");
        req.setQuantity(2);

        Booking confirmed = bookingService.createBooking(req, user);
        assertEquals("CONFIRMED", confirmed.getStatus());
        assertEquals(2000.0, confirmed.getTotalAmount());
        assertEquals(List.of("C-1", "C-2"), confirmed.getSeatNumbers());
        assertEquals(8, bookable.getTotalRemainingSeats());

        confirmed.setId("b1");
        when(bookingRepo.findById("b1")).thenReturn(Optional.of(confirmed));
        Booking cancelled = bookingService.cancelBooking("b1", user);
        assertEquals("CANCELLED", cancelled.getStatus());
        assertEquals(10, bookable.getTotalRemainingSeats());

        Event external = new Event();
        external.setId("e2");
        external.setTicketsAvailable(false);
        when(eventRepo.findById("e2")).thenReturn(Optional.of(external));

        CreateBookingRequest extReq = new CreateBookingRequest();
        extReq.setEventId("e2");
        extReq.setSeatTier("Any");
        extReq.setQuantity(1);

        assertThrows(ResponseStatusException.class, () -> bookingService.createBooking(extReq, user));
    }
}
