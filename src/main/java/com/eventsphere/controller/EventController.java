package com.eventsphere.controller;

import com.eventsphere.dto.EventDtos.CreateEventRequest;
import com.eventsphere.dto.EventDtos.LiveCrowdUpdateRequest;
import com.eventsphere.model.Event;
import com.eventsphere.model.User;
import com.eventsphere.service.AuthService;
import com.eventsphere.service.EventService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;
    private final AuthService authService;

    public EventController(EventService eventService, AuthService authService) {
        this.eventService = eventService;
        this.authService = authService;
    }

    @GetMapping
    public List<Event> listEvents(@RequestParam(required = false) String category,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) Boolean popularOnly) {
        return eventService.listEvents(category, q, popularOnly);
    }

    @GetMapping("/mine")
    public List<Event> listOrganizerEvents() {
        User organizer = authService.getCurrentUserOrThrow();
        return eventService.listByOrganizer(organizer.getId());
    }

    @GetMapping("/{id}")
    public Event getEvent(@PathVariable String id) {
        return eventService.getById(id);
    }

    @PostMapping
    public Event createEvent(@Valid @RequestBody CreateEventRequest req) {
        User organizer = authService.getCurrentUserOrThrow();
        return eventService.createEvent(req, organizer);
    }

    @PutMapping("/{id}")
    public Event updateEvent(@PathVariable String id, @Valid @RequestBody CreateEventRequest req) {
        User organizer = authService.getCurrentUserOrThrow();
        return eventService.updateEvent(id, req, organizer);
    }

    @PutMapping("/{id}/crowd")
    public Event updateLiveCrowd(@PathVariable String id, @Valid @RequestBody LiveCrowdUpdateRequest req) {
        User organizer = authService.getCurrentUserOrThrow();
        return eventService.updateLiveCrowd(id, req, organizer);
    }

    @PostMapping("/sync-popular")
    public List<Event> syncPopularEvents() {
        User organizer = authService.getCurrentUserOrThrow();
        return eventService.syncPopularEvents(organizer);
    }

    @DeleteMapping("/{id}")
    public Map<String, String> deleteEvent(@PathVariable String id) {
        User organizer = authService.getCurrentUserOrThrow();
        eventService.deleteEvent(id, organizer);
        return Map.of("status", "deleted");
    }
}
