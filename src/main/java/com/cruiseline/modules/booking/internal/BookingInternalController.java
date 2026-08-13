package com.cruiseline.modules.booking.internal;

import com.cruiseline.common.enums.BookingStatus;
import com.cruiseline.modules.booking.entity.CruiseBooking;
import com.cruiseline.modules.booking.internal.dto.BookingVoyageStats;
import com.cruiseline.modules.booking.repository.CruiseBookingRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Internal, service-to-service endpoints under /api/bookings/internal.
 * Called by other services (embarkation now) with a forwarded JWT.
 */
@Tag(name = "Booking (internal)", description = "Service-to-service endpoints")
@RestController
@RequestMapping("/api/bookings/internal")
public class BookingInternalController {

    private final CruiseBookingRepository bookingRepository;

    @Operation(summary = "Does this passenger have a CONFIRMED booking on this voyage?")
    @GetMapping("/confirmed")
    public boolean hasConfirmedBooking(@RequestParam Long passengerId, @RequestParam Long voyageId) {
        return bookingRepository.existsByLeadPassengerIdAndVoyageIdAndStatus(
                passengerId, voyageId, BookingStatus.CONFIRMED);
    }

    @Operation(summary = "Does this passenger have an active (non-cancelled) booking on this voyage?")
    @GetMapping("/active")
    public boolean hasActiveBooking(@RequestParam Long passengerId, @RequestParam Long voyageId) {
        return bookingRepository.existsByLeadPassengerIdAndVoyageIdAndStatusNot(
                passengerId, voyageId, BookingStatus.CANCELLED);
    }

    @Operation(summary = "Per-voyage booking stats for analytics (non-cancelled)")
    @GetMapping("/voyage-stats/{voyageId}")
    public BookingVoyageStats voyageStats(@PathVariable Long voyageId) {
        List<CruiseBooking> active = bookingRepository.findByVoyageId(voyageId).stream()
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .toList();
        long totalBookings = active.size();
        long totalPassengers = active.stream().mapToInt(CruiseBooking::getPaxCount).sum();
        BigDecimal totalRevenue = active.stream()
                .map(CruiseBooking::getTotalCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BookingVoyageStats(totalBookings, totalPassengers, totalRevenue);
    }

    public BookingInternalController(CruiseBookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }
}
