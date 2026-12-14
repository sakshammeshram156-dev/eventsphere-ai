package com.eventsphere.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Core Event document stored in MongoDB. Supports direct ticket booking,
 * external partner link fallback for popular events, and organizer live crowd % controls.
 */
@Document(collection = "events")
public class Event {

    @Id
    private String id;

    private String title;
    private String category;
    private String city;
    private String venue;
    private String venueAddress;
    private int venueCapacity;
    private String eventDateTime;
    private String endDateTime;
    private String description;
    private String accentTheme;

    private String organizerId;
    private String organizerName;

    private boolean popularEvent;
    private boolean ticketsAvailable;
    private String externalBookingUrl;

    /** Website share charged on top of the organizer's ticket prices. */
    private double platformFeePercent = 5.0;
    /** GST applied to the platform fee. */
    private double gstPercent = 18.0;

    /** Admin live toggle and crowd % override for their own event */
    private boolean live;
    private int liveCrowdPercent;

    private List<SeatTier> seatTiers = new ArrayList<>();
    private EventAnalysis cachedAnalysis;
    private Instant createdAt;

    public Event() {
        this.createdAt = Instant.now();
    }

    public int getTotalRemainingSeats() {
        if (!ticketsAvailable || seatTiers == null || seatTiers.isEmpty()) {
            return 0;
        }
        return seatTiers.stream().mapToInt(SeatTier::getRemainingSeats).sum();
    }

    public int getTotalBookedSeats() {
        if (seatTiers == null || seatTiers.isEmpty()) {
            return 0;
        }
        return seatTiers.stream().mapToInt(SeatTier::getBookedSeats).sum();
    }

    public boolean isDirectlyBookable() {
        return ticketsAvailable && getTotalRemainingSeats() > 0;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }

    public String getVenueAddress() { return venueAddress; }
    public void setVenueAddress(String venueAddress) { this.venueAddress = venueAddress; }

    public int getVenueCapacity() { return venueCapacity; }
    public void setVenueCapacity(int venueCapacity) { this.venueCapacity = venueCapacity; }

    public String getEventDateTime() { return eventDateTime; }
    public void setEventDateTime(String eventDateTime) { this.eventDateTime = eventDateTime; }

    public String getEndDateTime() { return endDateTime; }
    public void setEndDateTime(String endDateTime) { this.endDateTime = endDateTime; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getAccentTheme() { return accentTheme; }
    public void setAccentTheme(String accentTheme) { this.accentTheme = accentTheme; }

    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }

    public String getOrganizerName() { return organizerName; }
    public void setOrganizerName(String organizerName) { this.organizerName = organizerName; }

    public boolean isPopularEvent() { return popularEvent; }
    public void setPopularEvent(boolean popularEvent) { this.popularEvent = popularEvent; }

    public boolean isTicketsAvailable() { return ticketsAvailable; }
    public void setTicketsAvailable(boolean ticketsAvailable) { this.ticketsAvailable = ticketsAvailable; }

    public String getExternalBookingUrl() { return externalBookingUrl; }
    public void setExternalBookingUrl(String externalBookingUrl) { this.externalBookingUrl = externalBookingUrl; }

    public double getPlatformFeePercent() { return platformFeePercent; }
    public void setPlatformFeePercent(double platformFeePercent) { this.platformFeePercent = platformFeePercent; }

    public double getGstPercent() { return gstPercent; }
    public void setGstPercent(double gstPercent) { this.gstPercent = gstPercent; }

    public boolean isLive() { return live; }
    public void setLive(boolean live) { this.live = live; }

    public int getLiveCrowdPercent() { return liveCrowdPercent; }
    public void setLiveCrowdPercent(int liveCrowdPercent) { this.liveCrowdPercent = liveCrowdPercent; }

    public List<SeatTier> getSeatTiers() { return seatTiers; }
    public void setSeatTiers(List<SeatTier> seatTiers) { this.seatTiers = seatTiers; }

    public EventAnalysis getCachedAnalysis() { return cachedAnalysis; }
    public void setCachedAnalysis(EventAnalysis cachedAnalysis) { this.cachedAnalysis = cachedAnalysis; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
