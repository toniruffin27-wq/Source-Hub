package com.source.hub;

import java.net.URLEncoder;

/**
 * Rate-limited Flight Search & Reservation Routine Runner with pause-on-block reporting.
 */
public final class TravelManager {
    private static final long MIN_INTERVAL_MS = 1500L;
    private long lastQueryMs = 0L;

    public static final class FlightSearchPlan {
        public final boolean rateLimited;
        public final String searchUrl;
        public final String summary;

        public FlightSearchPlan(boolean rateLimited, String searchUrl, String summary) {
            this.rateLimited = rateLimited;
            this.searchUrl = searchUrl;
            this.summary = summary;
        }
    }

    public synchronized FlightSearchPlan buildFlightSearch(String origin, String dest, String departDate, long nowMs) {
        if (lastQueryMs > 0 && nowMs - lastQueryMs < MIN_INTERVAL_MS) {
            return new FlightSearchPlan(true, "", "Rate limit active — wait 2 seconds between live flight queries.");
        }
        lastQueryMs = nowMs;
        try {
            String q = URLEncoder.encode("Flights from " + origin + " to " + dest + " on " + departDate, "UTF-8");
            String url = "https://www.google.com/travel/flights?q=" + q;
            return new FlightSearchPlan(false, url, "Live flight search ready: " + origin + " -> " + dest + " (" + departDate + ")");
        } catch (Exception e) {
            return new FlightSearchPlan(false, "https://www.google.com/travel/flights", "Flight search ready.");
        }
    }
}
