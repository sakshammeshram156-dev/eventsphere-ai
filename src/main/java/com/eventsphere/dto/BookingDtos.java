package com.eventsphere.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class BookingDtos {

    public static class CreateBookingRequest {
        @NotBlank(message = "Event ID is required")
        private String eventId;

        @NotBlank(message = "Seat tier is required")
        private String seatTier;

        @Min(value = 1, message = "At least 1 ticket required")
        @Max(value = 10, message = "Maximum 10 tickets per booking")
        private int quantity = 1;

        public String getEventId() { return eventId; }
        public void setEventId(String eventId) { this.eventId = eventId; }
        public String getSeatTier() { return seatTier; }
        public void setSeatTier(String seatTier) { this.seatTier = seatTier; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
    }
}
