package com.eventsphere.model;

/**
 * Embedded seat zone / pricing tier inside an Event document.
 */
public class SeatTier {

    private String name;
    private double price;
    private int totalSeats;
    private int bookedSeats;
    private String zoneDescription;
    /** LOW, MODERATE, or HIGH */
    private String crowdTendency;

    public SeatTier() {}

    public SeatTier(String name, double price, int totalSeats, int bookedSeats,
                    String zoneDescription, String crowdTendency) {
        this.name = name;
        this.price = price;
        this.totalSeats = totalSeats;
        this.bookedSeats = bookedSeats;
        this.zoneDescription = zoneDescription;
        this.crowdTendency = crowdTendency;
    }

    public int getRemainingSeats() {
        return Math.max(0, totalSeats - bookedSeats);
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public int getTotalSeats() { return totalSeats; }
    public void setTotalSeats(int totalSeats) { this.totalSeats = totalSeats; }

    public int getBookedSeats() { return bookedSeats; }
    public void setBookedSeats(int bookedSeats) { this.bookedSeats = bookedSeats; }

    public String getZoneDescription() { return zoneDescription; }
    public void setZoneDescription(String zoneDescription) { this.zoneDescription = zoneDescription; }

    public String getCrowdTendency() { return crowdTendency; }
    public void setCrowdTendency(String crowdTendency) { this.crowdTendency = crowdTendency; }
}
