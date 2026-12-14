package com.eventsphere.dto;

import com.eventsphere.model.SeatTier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public class EventDtos {

    public static class CreateEventRequest {
        @NotBlank(message = "Title is required")
        private String title;

        @NotBlank(message = "Category is required")
        private String category;

        @NotBlank(message = "City is required")
        private String city;

        @NotBlank(message = "Venue is required")
        private String venue;

        private String venueAddress;

        @Min(value = 20, message = "Venue capacity must be at least 20")
        private int venueCapacity = 500;

        @NotBlank(message = "Event date/time is required")
        private String eventDateTime;

        private String endDateTime;
        private String description;
        private String accentTheme;

        private boolean popularEvent;
        private boolean ticketsAvailable = true;
        private String externalBookingUrl;
        @Min(value = 0, message = "Platform fee must be 0% or more")
        @Max(value = 100, message = "Platform fee cannot exceed 100%")
        private double platformFeePercent = 5.0;
        @Min(value = 0, message = "GST must be 0% or more")
        @Max(value = 100, message = "GST cannot exceed 100%")
        private double gstPercent = 18.0;

        private List<SeatTier> seatTiers;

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
        public List<SeatTier> getSeatTiers() { return seatTiers; }
        public void setSeatTiers(List<SeatTier> seatTiers) { this.seatTiers = seatTiers; }
    }

    public static class LiveCrowdUpdateRequest {
        private Boolean live;

        @Min(value = 0, message = "Crowd % must be between 0 and 100")
        @Max(value = 100, message = "Crowd % must be between 0 and 100")
        private Integer crowdPercent;

        public Boolean getLive() { return live; }
        public void setLive(Boolean live) { this.live = live; }
        public Integer getCrowdPercent() { return crowdPercent; }
        public void setCrowdPercent(Integer crowdPercent) { this.crowdPercent = crowdPercent; }
    }
}
