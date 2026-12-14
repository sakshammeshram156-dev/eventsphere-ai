package com.eventsphere.config;

import com.eventsphere.dto.AnalysisDtos.AnalyzeRequest;
import com.eventsphere.model.Event;
import com.eventsphere.model.SeatTier;
import com.eventsphere.model.User;
import com.eventsphere.repository.EventRepository;
import com.eventsphere.repository.UserRepository;
import com.eventsphere.service.AnalysisService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds initial demo accounts and curated local + popular external events
 * when MongoDB collections are empty.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final PasswordEncoder passwordEncoder;
    private final AnalysisService analysisService;

    public DataSeeder(UserRepository userRepository,
                      EventRepository eventRepository,
                      PasswordEncoder passwordEncoder,
                      AnalysisService analysisService) {
        this.userRepository = userRepository;
        this.eventRepository = eventRepository;
        this.passwordEncoder = passwordEncoder;
        this.analysisService = analysisService;
    }

    @Override
    public void run(String... args) {
        User organizer = userRepository.findByEmailIgnoreCase("organizer@eventsphere.in")
                .orElseGet(() -> userRepository.save(new User(
                        "Aarav Mehta (City Events)",
                        "organizer@eventsphere.in",
                        passwordEncoder.encode("admin123"),
                        "ADMIN"
                )));

        userRepository.findByEmailIgnoreCase("user@eventsphere.in")
                .orElseGet(() -> userRepository.save(new User(
                        "Riya Sharma",
                        "user@eventsphere.in",
                        passwordEncoder.encode("user123"),
                        "USER"
                )));

        if (eventRepository.count() == 0) {
            List<Event> seeds = List.of(
                    createBookableEvent(
                            "Indie Sunset Live: Prateek & Friends",
                            "Music",
                            "Bengaluru",
                            "Jayamahal Palace Grounds",
                            "Jayamahal Main Rd, Bengaluru",
                            2400,
                            "2026-12-19 18:30",
                            "2026-12-19 22:30",
                            "Open-air acoustic & indie rock evening under heritage banyan trees with artisan food stalls.",
                            "terracotta",
                            true,
                            organizer,
                            List.of(
                                    new SeatTier("VIP Front Lawn", 2299, 300, 210, "Closest standing/picnic zone near main stage", "HIGH"),
                                    new SeatTier("Club Deck", 1499, 700, 460, "Raised wooden deck with clear sightline & bar access", "MODERATE"),
                                    new SeatTier("Garden Quiet Tier", 899, 1400, 620, "Relaxed lawn seating near West Exit gate", "LOW")
                            )
                    ),
                    createBookableEvent(
                            "Java & Cloud Architecture Conclave",
                            "Tech",
                            "Hyderabad",
                            "HICC Novotel Convention Hall",
                            "Novotel & HICC Complex, HITEC City",
                            1200,
                            "2026-12-22 09:30",
                            "2026-12-22 17:30",
                            "Full-day engineering conference on distributed systems, Spring Boot 3, and real-time analytics.",
                            "cobalt",
                            false,
                            organizer,
                            List.of(
                                    new SeatTier("Executive Front", 1999, 250, 140, "Rows 1-8 with speaker Q&A mic proximity", "MODERATE"),
                                    new SeatTier("Main Auditorium", 1199, 650, 310, "Central tiered seating with dual projection view", "MODERATE"),
                                    new SeatTier("Balcony Desk Zone", 799, 300, 95, "Power-outlet desks & quieter acoustic zone", "LOW")
                            )
                    ),
                    createExternalPopularEvent(
                            "Coldplay: Music of the Spheres Encore",
                            "Music",
                            "Ahmedabad",
                            "Narendra Modi Stadium",
                            "Motera Stadium Rd, Sabarmati, Ahmedabad",
                            95000,
                            "2026-12-28 19:00",
                            "2026-12-28 23:00",
                            "Sold-out stadium world tour stop. Tickets are hosted via official partner portal, with full EventSphere crowd, stay, and transit intelligence.",
                            "amber",
                            "https://in.bookmyshow.com",
                            organizer
                    ),
                    createBookableEvent(
                            "Late Night Standup: Crowd Work Special",
                            "Comedy",
                            "Mumbai",
                            "Habitat Comedy Theatre, Khar",
                            "1st Road, Khar West, Mumbai",
                            320,
                            "2026-12-21 20:30",
                            "2026-12-21 22:15",
                            "90-minute unscripted improv and standup showcase featuring 4 touring comics.",
                            "plum",
                            true,
                            organizer,
                            List.of(
                                    new SeatTier("Front Row Tables", 999, 60, 48, "Direct stage banter zone with table service", "HIGH"),
                                    new SeatTier("Mid Theatre", 699, 160, 92, "Balanced view without spotlight pressure", "MODERATE"),
                                    new SeatTier("Side Mezzanine", 499, 100, 34, "Cozy corner seating near quick exit", "LOW")
                            )
                    ),
                    createExternalPopularEvent(
                            "Pro Kabaddi & City Derby Night",
                            "Sports",
                            "Pune",
                            "Balewadi Sports Complex",
                            "Mahalunge-Balewadi, Pune",
                            11000,
                            "2026-12-26 19:30",
                            "2026-12-26 22:00",
                            "High-energy doubleheader derby. Partner ticketing active; check peak metro & shuttle timing before heading out.",
                            "emerald",
                            "https://www.district.in",
                            organizer
                    )
            );

            for (Event event : seeds) {
                Event saved = eventRepository.save(event);
                saved.setCachedAnalysis(analysisService.buildBasicAnalysis(saved, new AnalyzeRequest()));
                eventRepository.save(saved);
            }
        }
    }

    private Event createBookableEvent(String title, String category, String city, String venue,
                                      String address, int capacity, String start, String end,
                                      String desc, String theme, boolean popular, User organizer,
                                      List<SeatTier> tiers) {
        Event e = new Event();
        e.setTitle(title);
        e.setCategory(category);
        e.setCity(city);
        e.setVenue(venue);
        e.setVenueAddress(address);
        e.setVenueCapacity(capacity);
        e.setEventDateTime(start);
        e.setEndDateTime(end);
        e.setDescription(desc);
        e.setAccentTheme(theme);
        e.setPopularEvent(popular);
        e.setTicketsAvailable(true);
        e.setExternalBookingUrl("");
        e.setOrganizerId(organizer.getId());
        e.setOrganizerName(organizer.getName());
        e.setSeatTiers(tiers);
        return e;
    }

    private Event createExternalPopularEvent(String title, String category, String city, String venue,
                                             String address, int capacity, String start, String end,
                                             String desc, String theme, String externalUrl, User organizer) {
        Event e = new Event();
        e.setTitle(title);
        e.setCategory(category);
        e.setCity(city);
        e.setVenue(venue);
        e.setVenueAddress(address);
        e.setVenueCapacity(capacity);
        e.setEventDateTime(start);
        e.setEndDateTime(end);
        e.setDescription(desc);
        e.setAccentTheme(theme);
        e.setPopularEvent(true);
        e.setTicketsAvailable(false);
        e.setExternalBookingUrl(externalUrl);
        e.setOrganizerId(organizer.getId());
        e.setOrganizerName(organizer.getName());
        return e;
    }
}
