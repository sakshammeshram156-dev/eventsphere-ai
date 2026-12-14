package com.eventsphere.service;

import com.eventsphere.dto.AnalysisDtos.AnalyzeRequest;
import com.eventsphere.model.Event;
import com.eventsphere.model.EventAnalysis;
import com.eventsphere.model.EventAnalysis.HourlyCrowdPoint;
import com.eventsphere.model.SeatTier;
import com.eventsphere.repository.EventRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.HttpOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Generates crowd density prediction, popularity forecasting, and seat suggestion
 * using Gemini API (gemini-3.8-flash) with an automatic Basic Statistical Engine fallback.
 */
@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final EventRepository eventRepository;
    private final ObjectMapper objectMapper;

    @Value("${eventsphere.ai.gemini-api-key:}")
    private String geminiApiKey;

    @Value("${eventsphere.ai.model:gemini-3.8-flash}")
    private String modelName;

    public AnalysisService(EventRepository eventRepository, ObjectMapper objectMapper) {
        this.eventRepository = eventRepository;
        this.objectMapper = objectMapper.copy()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public EventAnalysis getOrGenerate(Event event) {
        if (event.getCachedAnalysis() != null) {
            return event.getCachedAnalysis();
        }
        return analyzeAndSave(event, new AnalyzeRequest());
    }

    public EventAnalysis analyzeAndSave(Event event, AnalyzeRequest req) {
        AnalyzeRequest safeReq = req != null ? req : new AnalyzeRequest();
        EventAnalysis analysis = null;

        if (safeReq.isForceAi() && geminiApiKey != null && !geminiApiKey.isBlank()) {
            analysis = tryGeminiAnalysis(event, safeReq);
        }

        if (analysis == null) {
            analysis = buildBasicAnalysis(event, safeReq);
        }

        event.setCachedAnalysis(analysis);
        eventRepository.save(event);
        return analysis;
    }

    private EventAnalysis tryGeminiAnalysis(Event event, AnalyzeRequest req) {
        String prompt = buildPrompt(event, req);
        boolean isExpressKey = geminiApiKey.trim().startsWith("AQ.");
        try {
            Client.Builder builder = Client.builder()
                    .apiKey(geminiApiKey.trim())
                    .httpOptions(HttpOptions.builder().timeout(8000).build());
            if (isExpressKey) {
                builder.enterprise(true);
            }
            try (Client client = builder.build()) {
                GenerateContentConfig config = GenerateContentConfig.builder()
                        .responseMimeType("application/json")
                        .temperature(0.4f)
                        .build();

                GenerateContentResponse response =
                        client.models.generateContent(modelName, prompt, config);
                String raw = response.text();
                if (raw == null || raw.isBlank()) {
                    return null;
                }
                String cleaned = stripCodeFences(raw.trim());
                EventAnalysis parsed = objectMapper.readValue(cleaned, EventAnalysis.class);
                parsed.setSource("GEMINI_AI");
                parsed.setGeneratedAt(Instant.now());
                return parsed;
            }
        } catch (Exception ex) {
            log.warn("Gemini API call fell back to basic crowd engine: {}", ex.getMessage());
            return null;
        }
    }

    private String stripCodeFences(String text) {
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            if (firstNewline > 0) {
                text = text.substring(firstNewline + 1);
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
        }
        return text.trim();
    }

    private String buildPrompt(Event event, AnalyzeRequest req) {
        StringBuilder tiersInfo = new StringBuilder();
        if (event.getSeatTiers() != null && !event.getSeatTiers().isEmpty()) {
            for (SeatTier tier : event.getSeatTiers()) {
                tiersInfo.append(String.format("- %s: price=%.0f, remaining=%d/%d, crowdTendency=%s (%s)%n",
                        tier.getName(), tier.getPrice(), tier.getRemainingSeats(), tier.getTotalSeats(),
                        tier.getCrowdTendency(), tier.getZoneDescription()));
            }
        } else {
            tiersInfo.append("- General External Admission (tickets hosted on official partner portal)\n");
        }

        return """
                You are an event crowd analyst for EventSphere.
                Analyze the event below and return ONLY valid JSON matching the exact schema.

                Event:
                - Title: %s
                - Category: %s
                - City: %s | Venue: %s
                - Capacity: %d | Booked on platform: %d
                - Start: %s
                - Live Organizer Status: %s (Organizer Crowd Override: %d%%)
                - Seat Tiers:
                %s
                - User Seat Priority: %s | Group Size: %d

                Required JSON:
                {
                  "predictedOccupancyPercent": 82,
                  "crowdLevel": "HIGH",
                  "peakArrivalWindow": "6:15 PM - 7:05 PM",
                  "crowdSummary": "Concise 2-sentence crowd density summary.",
                  "hourlyTimeline": [
                    {"timeSlot": "T-90m", "densityPercent": 24, "note": "Gates open, smooth entry"},
                    {"timeSlot": "T-45m", "densityPercent": 58, "note": "Main crowd wave arrives"},
                    {"timeSlot": "T-15m", "densityPercent": 86, "note": "Peak gate congestion"},
                    {"timeSlot": "Main", "densityPercent": 90, "note": "Seated in main zones"},
                    {"timeSlot": "Exit", "densityPercent": 72, "note": "Staggered exit"}
                  ],
                  "popularityScore": 86,
                  "demandTrend": "SURGING",
                  "sellOutForecast": "Concise demand and sell-out forecast.",
                  "audienceProfile": "Expected attendee mix.",
                  "recommendedTier": "Exact tier name or Best General Section",
                  "seatSuggestionReason": "Why this tier matches the user preference.",
                  "suggestedSeatCodes": ["B-14", "B-15"]
                }
                """.formatted(
                event.getTitle(),
                event.getCategory(),
                event.getCity(),
                event.getVenue(),
                event.getVenueCapacity(),
                event.getTotalBookedSeats(),
                event.getEventDateTime(),
                event.isLive() ? "LIVE NOW" : "Scheduled",
                event.getLiveCrowdPercent(),
                tiersInfo,
                req.getSeatPreference(),
                req.getGroupSize()
        );
    }

    /**
     * Normal crowd density, popularity, and seat analysis engine (works offline or as AI fallback).
     */
    public EventAnalysis buildBasicAnalysis(Event event, AnalyzeRequest req) {
        EventAnalysis analysis = new EventAnalysis();
        boolean hasLiveOverride = event.getLiveCrowdPercent() > 0;
        analysis.setSource(hasLiveOverride || event.isLive() ? "ORGANIZER_LIVE" : "BASIC_ENGINE");
        analysis.setGeneratedAt(Instant.now());

        int capacity = Math.max(50, event.getVenueCapacity());
        int booked = event.getTotalBookedSeats();
        double bookedRatio = Math.min(1.0, (double) booked / capacity);

        int baseScore = event.isPopularEvent() ? 78 : 56;
        if ("Music".equalsIgnoreCase(event.getCategory()) || "Sports".equalsIgnoreCase(event.getCategory())) {
            baseScore += 8;
        }
        if (!event.isTicketsAvailable()) {
            baseScore += 6;
        }
        int popularityScore = Math.min(98, baseScore + (int) Math.round(bookedRatio * 18));
        int occupancy = hasLiveOverride
                ? Math.max(5, Math.min(100, event.getLiveCrowdPercent()))
                : Math.min(97, Math.max(35, (int) Math.round(popularityScore * 0.90)));

        String crowdLevel = crowdLevelFor(occupancy);
        String demandTrend = popularityScore >= 85 ? "SURGING" : popularityScore >= 72 ? "RISING" : "STEADY";

        analysis.setPredictedOccupancyPercent(occupancy);
        analysis.setCrowdLevel(crowdLevel);
        analysis.setPeakArrivalWindow(event.isLive() ? "LIVE NOW — Active Gate Flow" : "45 min - 15 min before start");
        analysis.setCrowdSummary(event.isLive()
                ? String.format("Event is LIVE at %s with %d%% reported crowd (%s density).",
                event.getVenue(), occupancy, crowdLevel.toLowerCase())
                : String.format("Expected %d%% venue occupancy (%s density) at %s. Gate queues peak 25 minutes before start.",
                occupancy, crowdLevel.toLowerCase(), event.getVenue()));

        analysis.setHourlyTimeline(List.of(
                new HourlyCrowdPoint("T-90m", Math.max(12, occupancy - 55), "Doors open, light entry"),
                new HourlyCrowdPoint("T-45m", Math.max(25, occupancy - 26), "Steady crowd buildup"),
                new HourlyCrowdPoint("T-15m", Math.min(98, occupancy - 4), "Peak gate & concourse rush"),
                new HourlyCrowdPoint("Main", occupancy, "Main event crowd density"),
                new HourlyCrowdPoint("Exit", Math.max(28, occupancy - 16), "Staggered exit wave")
        ));

        analysis.setPopularityScore(popularityScore);
        analysis.setDemandTrend(demandTrend);
        analysis.setSellOutForecast(event.isDirectlyBookable()
                ? String.format("%d seats left across active tiers; %s demand.",
                event.getTotalRemainingSeats(), demandTrend.toLowerCase())
                : "High demand; tickets are hosted on the official partner booking link.");
        analysis.setAudienceProfile(String.format("%s audience in %s (group size %d)",
                event.getCategory(), event.getCity(), Math.max(1, req.getGroupSize())));

        SeatTier bestTier = pickRecommendedTier(event.getSeatTiers(), req.getSeatPreference());
        if (bestTier != null) {
            analysis.setRecommendedTier(bestTier.getName());
            analysis.setSeatSuggestionReason(buildSeatReason(bestTier, req));
            List<String> codes = new ArrayList<>();
            int startNum = bestTier.getBookedSeats() + 11;
            int count = Math.min(4, Math.max(1, req.getGroupSize()));
            String prefix = bestTier.getName().substring(0, 1).toUpperCase();
            for (int i = 0; i < count; i++) {
                codes.add(prefix + "-" + (startNum + i));
            }
            analysis.setSuggestedSeatCodes(codes);
        } else {
            analysis.setRecommendedTier("Mid-Bowl Lower Level (Partner Link)");
            analysis.setSeatSuggestionReason("Balanced sightline with quick aisle access.");
            analysis.setSuggestedSeatCodes(List.of("M-204", "M-205"));
        }

        return analysis;
    }

    public static String crowdLevelFor(int occupancy) {
        if (occupancy >= 85) return "PEAK";
        if (occupancy >= 70) return "HIGH";
        if (occupancy >= 45) return "MODERATE";
        return "QUIET";
    }

    private SeatTier pickRecommendedTier(List<SeatTier> tiers, String preference) {
        if (tiers == null || tiers.isEmpty()) {
            return null;
        }
        List<SeatTier> available = tiers.stream()
                .filter(t -> t.getRemainingSeats() > 0)
                .toList();
        if (available.isEmpty()) {
            available = tiers;
        }

        String pref = preference == null ? "BALANCED" : preference.toUpperCase();
        return switch (pref) {
            case "BUDGET" -> available.stream().min(Comparator.comparingDouble(SeatTier::getPrice)).orElse(available.get(0));
            case "VIP" -> available.stream().max(Comparator.comparingDouble(SeatTier::getPrice)).orElse(available.get(0));
            case "LOW_CROWD" -> available.stream()
                    .filter(t -> "LOW".equalsIgnoreCase(t.getCrowdTendency()))
                    .findFirst()
                    .orElse(available.get(available.size() - 1));
            case "BEST_VIEW" -> available.stream()
                    .filter(t -> t.getName().toLowerCase().contains("club")
                            || t.getName().toLowerCase().contains("front")
                            || t.getName().toLowerCase().contains("vip"))
                    .findFirst()
                    .orElse(available.get(0));
            default -> available.size() > 1 ? available.get(1) : available.get(0);
        };
    }

    private String buildSeatReason(SeatTier tier, AnalyzeRequest req) {
        return String.format("Matched to %s priority for %d guest(s): %s (%d seats open, %s crowd zone).",
                req.getSeatPreference().toLowerCase().replace('_', ' '),
                Math.max(1, req.getGroupSize()),
                tier.getZoneDescription() != null ? tier.getZoneDescription() : tier.getName(),
                tier.getRemainingSeats(),
                tier.getCrowdTendency() != null ? tier.getCrowdTendency().toLowerCase() : "moderate");
    }
}
