package com.cruiseline.modules.booking.internal.dto;

import java.math.BigDecimal;

/** Per-voyage booking figures for analytics (non-cancelled bookings only). */
public class BookingVoyageStats {
    private long totalBookings;
    private long totalPassengers;
    private BigDecimal totalRevenue;

    public BookingVoyageStats() {
    }

    public BookingVoyageStats(long totalBookings, long totalPassengers, BigDecimal totalRevenue) {
        this.totalBookings = totalBookings;
        this.totalPassengers = totalPassengers;
        this.totalRevenue = totalRevenue;
    }

    public long getTotalBookings() { return totalBookings; }
    public long getTotalPassengers() { return totalPassengers; }
    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public void setTotalBookings(long v) { this.totalBookings = v; }
    public void setTotalPassengers(long v) { this.totalPassengers = v; }
    public void setTotalRevenue(BigDecimal v) { this.totalRevenue = v; }
}
