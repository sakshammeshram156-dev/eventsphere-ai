package com.eventsphere.dto;

public class AnalysisDtos {

    public static class AnalyzeRequest {
        /** BALANCED, LOW_CROWD, BEST_VIEW, BUDGET, VIP */
        private String seatPreference = "BALANCED";
        private int groupSize = 2;
        private boolean forceAi = true;

        public String getSeatPreference() { return seatPreference; }
        public void setSeatPreference(String seatPreference) { this.seatPreference = seatPreference; }
        public int getGroupSize() { return groupSize; }
        public void setGroupSize(int groupSize) { this.groupSize = groupSize; }
        public boolean isForceAi() { return forceAi; }
        public void setForceAi(boolean forceAi) { this.forceAi = forceAi; }
    }
}
