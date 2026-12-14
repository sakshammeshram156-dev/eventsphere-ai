package com.eventsphere.service;

import com.eventsphere.dto.AnalysisDtos.AnalyzeRequest;
import com.eventsphere.dto.EventDtos.CreateEventRequest;
import com.eventsphere.dto.EventDtos.LiveCrowdUpdateRequest;
import com.eventsphere.model.Event;
import com.eventsphere.model.SeatTier;
import com.eventsphere.model.User;
import com.eventsphere.repository.EventRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final AnalysisService analysisService;

    public EventService(EventRepository eventRepository, AnalysisService analysisService) {
        this.eventRepository = eventRepository;
        this.analysisService = analysisService;
    }

    public List<Event> listEvents(String category, String query, Boolean popularOnly) {
        List<Event> events = eventRepository.findAllByOrderByCreatedAtDesc();
        return events.stream()
                .filter(e -> category == null || category.isBlank() || "ALL".equalsIgnoreCase(category)
                        || category.equalsIgnoreCase(e.getCategory()))
                .filter(e -> popularOnly == null || !popularOnly || e.isPopularEvent())
                .filter(e -> matchesQuery(e, query))
                .toList();
    }

    public List<Event> listByOrganizer(String organizerId) {
        return eventRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId);
    }

    public Event getById(String id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
    }

    public Event createEvent(CreateEventRequest req, User organizer) {
        Event event = new Event();
        applyRequestFields(event, req);
        event.setOrganizerId(organizer.getId());
        event.setOrganizerName(organizer.getName());

        if (req.isTicketsAvailable()) {
            event.setSeatTiers(buildDefaultTiers(req.getVenueCapacity()));
            if (req.getSeatTiers() != null && !req.getSeatTiers().isEmpty()) {
                mergeSeatTierUpdates(event, req.getSeatTiers());
            }
        }

        Event saved = eventRepository.save(event);
        saved.setCachedAnalysis(analysisService.buildBasicAnalysis(saved, new AnalyzeRequest()));
        return eventRepository.save(saved);
    }

    public Event updateEvent(String id, CreateEventRequest req, User organizer) {
        Event event = getOwnedEventOrThrow(id, organizer);
        applyRequestFields(event, req);
        if (req.isTicketsAvailable()) {
            if (req.getSeatTiers() != null && !req.getSeatTiers().isEmpty()) {
                mergeSeatTierUpdates(event, req.getSeatTiers());
            } else if (event.getSeatTiers() == null || event.getSeatTiers().isEmpty()) {
                event.setSeatTiers(buildDefaultTiers(req.getVenueCapacity()));
            }
        }
        Event saved = eventRepository.save(event);
        saved.setCachedAnalysis(analysisService.buildBasicAnalysis(saved, new AnalyzeRequest()));
        return eventRepository.save(saved);
    }

    /**
     * Allows an organizer (ADMIN) to toggle LIVE status and update crowd % on their own event.
     */
    public Event updateLiveCrowd(String id, LiveCrowdUpdateRequest req, User organizer) {
        Event event = getOwnedEventOrThrow(id, organizer);
        if (req.getLive() != null) {
            event.setLive(req.getLive());
        }
        if (req.getCrowdPercent() != null) {
            event.setLiveCrowdPercent(Math.max(0, Math.min(100, req.getCrowdPercent())));
        }
        event.setCachedAnalysis(analysisService.buildBasicAnalysis(event, new AnalyzeRequest()));
        return eventRepository.save(event);
    }

    public void deleteEvent(String id, User organizer) {
        Event event = getOwnedEventOrThrow(id, organizer);
        eventRepository.delete(event);
    }

    /**
     * Automatically adds curated popular city events whose tickets are hosted externally
     * (giving users the official booking link + crowd & seat analysis).
     */
    public List<Event> syncPopularEvents(User organizer) {
        List<Event> existing = eventRepository.findAll();
        List<Event> added = new java.util.ArrayList<>();

        Event festival = buildExternalPopularEvent(
                "Lollapalooza India Weekend Pass",
                "Music",
                "Mumbai",
                "Mahalaxmi Racecourse",
                45000,
                "2026-12-20 15:00",
                "2026-12-20 23:00",
                "Multi-stage international music & arts festival featuring 40+ artists.",
                "https://www.bookmyshow.com",
                organizer
        );

        Event expo = buildExternalPopularEvent(
                "Bengaluru Tech & AI Builders Expo",
                "Tech",
                "Bengaluru",
                "BIEC Exhibition Centre",
                12000,
                "2026-12-27 09:30",
                "2026-12-27 18:30",
                "Annual developer & hardware summit with 60+ product booths and keynotes.",
                "https://www.townscript.com",
                organizer
        );

        for (Event candidate : List.of(festival, expo)) {
            boolean alreadyPresent = existing.stream()
                    .anyMatch(e -> e.getTitle().equalsIgnoreCase(candidate.getTitle()));
            if (!alreadyPresent) {
                Event saved = eventRepository.save(candidate);
                saved.setCachedAnalysis(analysisService.buildBasicAnalysis(saved, new AnalyzeRequest()));
                added.add(eventRepository.save(saved));
            }
        }
        return added;
    }

    private Event getOwnedEventOrThrow(String id, User organizer) {
        Event event = getById(id);
        if (event.getOrganizerId() != null && !event.getOrganizerId().equals(organizer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only modify your own events.");
        }
        return event;
    }

    private void applyRequestFields(Event event, CreateEventRequest req) {
        event.setTitle(req.getTitle().trim());
        event.setCategory(req.getCategory().trim());
        event.setCity(req.getCity().trim());
        event.setVenue(req.getVenue().trim());
        event.setVenueAddress(req.getVenueAddress() != null && !req.getVenueAddress().isBlank()
                ? req.getVenueAddress().trim() : req.getVenue().trim() + ", " + req.getCity().trim());
        event.setVenueCapacity(req.getVenueCapacity());
        event.setEventDateTime(req.getEventDateTime().trim());
        event.setEndDateTime(req.getEndDateTime() != null && !req.getEndDateTime().isBlank()
                ? req.getEndDateTime().trim() : "Late Evening");
        event.setDescription(req.getDescription() != null ? req.getDescription().trim() : "");
        event.setAccentTheme(req.getAccentTheme() != null && !req.getAccentTheme().isBlank()
                ? req.getAccentTheme() : pickAccentForCategory(req.getCategory()));
        event.setPopularEvent(req.isPopularEvent());
        event.setTicketsAvailable(req.isTicketsAvailable());
        event.setPlatformFeePercent(req.getPlatformFeePercent());
        event.setGstPercent(req.getGstPercent());

        if (!req.isTicketsAvailable() && (req.getExternalBookingUrl() == null || req.getExternalBookingUrl().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "External booking link is required when tickets are not sold directly on EventSphere.");
        }
        event.setExternalBookingUrl(req.getExternalBookingUrl() != null ? req.getExternalBookingUrl().trim() : "");
    }

    private List<SeatTier> buildDefaultTiers(int cap) {
        return List.of(
                new SeatTier("VIP Front", 2499, Math.max(10, (int) (cap * 0.15)), 0,
                        "Front-stage reserved seating with express lane", "HIGH"),
                new SeatTier("Club Lounge", 1499, Math.max(20, (int) (cap * 0.35)), 0,
                        "Elevated center sightline with lounge access", "MODERATE"),
                new SeatTier("Balcony Quiet", 799, Math.max(20, (int) (cap * 0.50)), 0,
                        "Budget-friendly upper tier near quick-exit stairs", "LOW")
        );
    }

    private Event buildExternalPopularEvent(String title, String category, String city, String venue,
                                            int capacity, String start, String end, String desc,
                                            String externalUrl, User organizer) {
        Event e = new Event();
        e.setTitle(title);
        e.setCategory(category);
        e.setCity(city);
        e.setVenue(venue);
        e.setVenueAddress(venue + ", " + city);
        e.setVenueCapacity(capacity);
        e.setEventDateTime(start);
        e.setEndDateTime(end);
        e.setDescription(desc);
        e.setAccentTheme(pickAccentForCategory(category));
        e.setOrganizerId(organizer.getId());
        e.setOrganizerName(organizer.getName());
        e.setPopularEvent(true);
        e.setTicketsAvailable(false);
        e.setExternalBookingUrl(externalUrl);
        return e;
    }

    private boolean matchesQuery(Event e, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String q = query.toLowerCase(Locale.ROOT).trim();
        return (e.getTitle() != null && e.getTitle().toLowerCase(Locale.ROOT).contains(q))
                || (e.getCity() != null && e.getCity().toLowerCase(Locale.ROOT).contains(q))
                || (e.getVenue() != null && e.getVenue().toLowerCase(Locale.ROOT).contains(q))
                || (e.getCategory() != null && e.getCategory().toLowerCase(Locale.ROOT).contains(q));
    }

    private String pickAccentForCategory(String category) {
        if (category == null) return "terracotta";
        return switch (category.toLowerCase(Locale.ROOT)) {
            case "music" -> "terracotta";
            case "tech" -> "cobalt";
            case "sports" -> "emerald";
            case "comedy" -> "amber";
            default -> "plum";
        };
    }

    private void mergeSeatTierUpdates(Event event, List<SeatTier> requestedTiers) {
        List<SeatTier> existing = event.getSeatTiers();
        for (SeatTier requested : requestedTiers) {
            if (requested.getPrice() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket prices cannot be negative.");
            }
            SeatTier match = existing == null ? null : existing.stream()
                    .filter(t -> t.getName().equalsIgnoreCase(requested.getName()))
                    .findFirst().orElse(null);
            if (match != null) {
                match.setPrice(requested.getPrice());
            } else {
                if (existing == null) {
                    event.setSeatTiers(new java.util.ArrayList<>());
                    existing = event.getSeatTiers();
                }
                existing.add(requested);
            }
        }
    }
}
