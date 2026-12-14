package com.eventsphere.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Normal crowd & seat analysis output for an Event.
 */
public class EventAnalysis {

    private String source; // "GEMINI_AI", "ORGANIZER_LIVE", or "BASIC_ENGINE"
    private Instant generatedAt;

    // 1. Crowd Density Prediction
    private int predictedOccupancyPercent;
    private String crowdLevel; // QUIET, MODERATE, HIGH, PEAK
    private String peakArrivalWindow;
    private String crowdSummary;
    private List<HourlyCrowdPoint> hourlyTimeline = new ArrayList<>();

    // 2. Event Popularity Forecasting
    private int popularityScore; // 0 - 100
    private String demandTrend; // STEADY, RISING, SURGING
    private String sellOutForecast;
    private String audienceProfile;

    // 3. Seat Suggestion
    private String recommendedTier;
    private String seatSuggestionReason;
    private List<String> suggestedSeatCodes = new ArrayList<>();

    public static class HourlyCrowdPoint {
        private String timeSlot;
        private int densityPercent;
        private String note;

        public HourlyCrowdPoint() {}
        public HourlyCrowdPoint(String timeSlot, int densityPercent, String note) {
            this.timeSlot = timeSlot;
            this.densityPercent = densityPercent;
            this.note = note;
        }

        public String getTimeSlot() { return timeSlot; }
        public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }
        public int getDensityPercent() { return densityPercent; }
        public void setDensityPercent(int densityPercent) { this.densityPercent = densityPercent; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }

    public int getPredictedOccupancyPercent() { return predictedOccupancyPercent; }
    public void setPredictedOccupancyPercent(int predictedOccupancyPercent) { this.predictedOccupancyPercent = predictedOccupancyPercent; }

    public String getCrowdLevel() { return crowdLevel; }
    public void setCrowdLevel(String crowdLevel) { this.crowdLevel = crowdLevel; }

    public String getPeakArrivalWindow() { return peakArrivalWindow; }
    public void setPeakArrivalWindow(String peakArrivalWindow) { this.peakArrivalWindow = peakArrivalWindow; }

    public String getCrowdSummary() { return crowdSummary; }
    public void setCrowdSummary(String crowdSummary) { this.crowdSummary = crowdSummary; }

    public List<HourlyCrowdPoint> getHourlyTimeline() { return hourlyTimeline; }
    public void setHourlyTimeline(List<HourlyCrowdPoint> hourlyTimeline) { this.hourlyTimeline = hourlyTimeline; }

    public int getPopularityScore() { return popularityScore; }
    public void setPopularityScore(int popularityScore) { this.popularityScore = popularityScore; }

    public String getDemandTrend() { return demandTrend; }
    public void setDemandTrend(String demandTrend) { this.demandTrend = demandTrend; }

    public String getSellOutForecast() { return sellOutForecast; }
    public void setSellOutForecast(String sellOutForecast) { this.sellOutForecast = sellOutForecast; }

    public String getAudienceProfile() { return audienceProfile; }
    public void setAudienceProfile(String audienceProfile) { this.audienceProfile = audienceProfile; }

    public String getRecommendedTier() { return recommendedTier; }
    public void setRecommendedTier(String recommendedTier) { this.recommendedTier = recommendedTier; }

    public String getSeatSuggestionReason() { return seatSuggestionReason; }
    public void setSeatSuggestionReason(String seatSuggestionReason) { this.seatSuggestionReason = seatSuggestionReason; }

    public List<String> getSuggestedSeatCodes() { return suggestedSeatCodes; }
    public void setSuggestedSeatCodes(List<String> suggestedSeatCodes) { this.suggestedSeatCodes = suggestedSeatCodes; }
}
