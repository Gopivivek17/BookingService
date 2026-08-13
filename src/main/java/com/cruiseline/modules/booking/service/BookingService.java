package com.cruiseline.modules.booking.service;

import com.cruiseline.common.audit.AuditService;
import com.cruiseline.common.dto.PagedResponse;
import com.cruiseline.common.enums.*;
import com.cruiseline.exception.BusinessRuleException;
import com.cruiseline.exception.ResourceNotFoundException;
import com.cruiseline.modules.booking.client.VoyageClient;
import com.cruiseline.modules.booking.client.dto.CabinSnapshot;
import com.cruiseline.modules.booking.client.dto.VoyageInfo;
import com.cruiseline.modules.booking.dto.*;
import com.cruiseline.modules.booking.entity.CruiseBooking;
import com.cruiseline.modules.booking.entity.PassengerDetail;
import com.cruiseline.modules.booking.notification.NotificationService;
import com.cruiseline.modules.booking.repository.CruiseBookingRepository;
import com.cruiseline.modules.booking.repository.PassengerDetailRepository;
import feign.FeignException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Handles booking lifecycle: creation (with cabin lock + availability
 * decrement), payment recording, cancellation, and amendment.
 *
 * Microservices note: cabins/voyages live in voyage-service, so this service
 * READS them via VoyageClient (Feign) and asks voyage-service to occupy/release
 * cabins rather than touching that data directly. Cross-service mutations
 * (occupy/release) run at the END of each @Transactional method so that, if the
 * remote call fails, the local booking changes roll back.
 */
@Service
public class BookingService {

    private final CruiseBookingRepository bookingRepository;
    private final PassengerDetailRepository passengerRepository;
    private final VoyageClient voyageClient;
    private final AuditService auditService;
    private final NotificationService notificationService;

    @Transactional
    public BookingResponse createBooking(Long leadPassengerId, BookingRequest req) {
        VoyageInfo voyage = getVoyageOrThrow(req.getVoyageId());
        if (!"OPEN".equals(voyage.getStatus())) {
            throw new BusinessRuleException(
                "Bookings are only accepted while the voyage is OPEN; this voyage is " + voyage.getStatus());
        }

        CabinSnapshot cabin = getCabinOrThrow(req.getCabinId());
        if (!"AVAILABLE".equals(cabin.getCabinStatus())) {
            throw new BusinessRuleException("Cabin " + cabin.getCabinNumber() + " is not available");
        }
        if (req.getPaxCount() > cabin.getMaxOccupancy()) {
            throw new BusinessRuleException("Passenger count exceeds cabin max occupancy of " + cabin.getMaxOccupancy());
        }
        if (cabin.getAvailableCabins() <= 0) {
            throw new BusinessRuleException("No cabins available in this category");
        }

        BigDecimal totalCost = cabin.getBasePrice().multiply(BigDecimal.valueOf(req.getPaxCount()));

        CruiseBooking booking = CruiseBooking.builder()
                .leadPassengerId(leadPassengerId)
                .voyageId(req.getVoyageId())
                .cabinId(cabin.getCabinId())
                .voyageName(voyage.getVoyageName())   // denormalized snapshot
                .cabinNumber(cabin.getCabinNumber())  // denormalized snapshot
                .paxCount(req.getPaxCount())
                .bookingDate(LocalDate.now())
                .totalCost(totalCost)
                .amountPaid(BigDecimal.ZERO)
                .balanceDue(totalCost)
                .diningPreference(req.getDiningPreference())
                .status(BookingStatus.TENTATIVE)
                .build();
        booking = bookingRepository.save(booking);

        final CruiseBooking savedBooking = booking;
        List<PassengerDetail> passengers = req.getPassengers().stream()
                .map(p -> PassengerDetail.builder()
                        .booking(savedBooking)
                        .name(p.getName())
                        .dateOfBirth(p.getDateOfBirth())
                        .gender(p.getGender())
                        .nationality(p.getNationality())
                        .passportNumber(p.getPassportNumber())
                        .passportExpiry(p.getPassportExpiry())
                        .dietaryRestrictions(p.getDietaryRestrictions())
                        .medicalNotes(p.getMedicalNotes())
                        .emergencyContact(p.getEmergencyContact())
                        .status(PassengerStatus.ACTIVE)
                        .build())
                .toList();
        passengerRepository.saveAll(passengers);

        // Cross-service mutation LAST: if this fails, the whole tx rolls back.
        voyageClient.occupyCabin(cabin.getCabinId());

        auditService.record("BOOKING_CREATED", "CruiseBooking");
        notificationService.notify(leadPassengerId,
            "Your booking for " + voyage.getVoyageName() + " is confirmed as reference "
                + bookingRef(booking.getBookingId()) + ". Cabin " + cabin.getCabinNumber()
                + " for " + req.getPaxCount() + " guest(s). A balance of " + money(booking.getBalanceDue())
                + " is due to complete your booking.", NotificationCategory.BOOKING);
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long id) {
        return toResponse(findBooking(id));
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingResponse> myBookings(Long leadPassengerId, Pageable pageable) {
        var page = bookingRepository.findByLeadPassengerId(leadPassengerId, pageable)
                .map(this::toResponse);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingResponse> bookingsByVoyage(Long voyageId, Pageable pageable) {
        var page = bookingRepository.findByVoyageId(voyageId, pageable).map(this::toResponse);
        return PagedResponse.from(page);
    }

    @Transactional
    public BookingResponse recordPayment(Long id, PaymentRequest req, Long requesterId, boolean privileged) {
        CruiseBooking booking = findBooking(id);
        assertOwner(booking, requesterId, privileged);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new BusinessRuleException("Cannot record payment on a cancelled booking");
        }
        BigDecimal newPaid = booking.getAmountPaid().add(req.getAmount());
        if (newPaid.compareTo(booking.getTotalCost()) > 0) {
            throw new BusinessRuleException("Payment exceeds the outstanding balance");
        }
        booking.setAmountPaid(newPaid);
        booking.setBalanceDue(booking.getTotalCost().subtract(newPaid));
        boolean confirmed = false;
        if (booking.getBalanceDue().compareTo(BigDecimal.ZERO) == 0) {
            booking.setStatus(BookingStatus.CONFIRMED);
            confirmed = true;
        }
        auditService.record("BOOKING_PAYMENT_RECORDED", "CruiseBooking");
        notificationService.notify(booking.getLeadPassengerId(),
            confirmed
                ? "Thank you! Your payment is complete and booking " + bookingRef(booking.getBookingId())
                    + " for " + booking.getVoyageName() + " is now fully confirmed. We look forward to welcoming you aboard."
                : "We've received your payment of " + money(req.getAmount()) + " for booking "
                    + bookingRef(booking.getBookingId()) + " (" + booking.getVoyageName() + "). Remaining balance: "
                    + money(booking.getBalanceDue()) + ".",
            NotificationCategory.BOOKING);
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse cancelBooking(Long id, Long requesterId, boolean privileged) {
        CruiseBooking booking = findBooking(id);
        assertOwner(booking, requesterId, privileged);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new BusinessRuleException("Booking is already cancelled");
        }
        booking.setStatus(BookingStatus.CANCELLED);

        passengerRepository.findByBookingBookingId(id)
                .forEach(p -> p.setStatus(PassengerStatus.CANCELLED));

        // Ask voyage-service to release the cabin (restores category availability).
        voyageClient.releaseCabin(booking.getCabinId());

        auditService.record("BOOKING_CANCELLED", "CruiseBooking");
        notificationService.notify(booking.getLeadPassengerId(),
            "Your booking " + bookingRef(booking.getBookingId()) + " for " + booking.getVoyageName()
                + " has been cancelled. If this was a mistake, please contact guest services.",
            NotificationCategory.BOOKING);
        return toResponse(booking);
    }

    @Transactional
    public BookingResponse amendBooking(Long id, AmendBookingRequest req, Long requesterId, boolean privileged) {
        CruiseBooking booking = findBooking(id);
        assertOwner(booking, requesterId, privileged);
        if (booking.getStatus() != BookingStatus.TENTATIVE) {
            throw new BusinessRuleException(
                "Only TENTATIVE bookings can be amended; this booking is " + booking.getStatus());
        }

        CabinSnapshot newCabin = getCabinOrThrow(req.getCabinId());
        boolean cabinChanged = !booking.getCabinId().equals(newCabin.getCabinId());
        if (cabinChanged && !"AVAILABLE".equals(newCabin.getCabinStatus())) {
            throw new BusinessRuleException("Cabin " + newCabin.getCabinNumber() + " is not available");
        }
        if (req.getPaxCount() > newCabin.getMaxOccupancy()) {
            throw new BusinessRuleException(
                "Passenger count exceeds cabin max occupancy of " + newCabin.getMaxOccupancy());
        }

        BigDecimal newTotal = newCabin.getBasePrice().multiply(BigDecimal.valueOf(req.getPaxCount()));
        if (booking.getAmountPaid().compareTo(newTotal) > 0) {
            throw new BusinessRuleException(
                "Amount already paid ($" + booking.getAmountPaid() + ") exceeds the new total ($" + newTotal + ")");
        }

        Long oldCabinId = booking.getCabinId();
        if (cabinChanged) {
            booking.setCabinId(newCabin.getCabinId());
            booking.setCabinNumber(newCabin.getCabinNumber());
        }

        booking.setPaxCount(req.getPaxCount());
        booking.setDiningPreference(req.getDiningPreference());
        booking.setTotalCost(newTotal);
        booking.setBalanceDue(newTotal.subtract(booking.getAmountPaid()));
        if (booking.getBalanceDue().compareTo(BigDecimal.ZERO) == 0) {
            booking.setStatus(BookingStatus.CONFIRMED);
        }

        // Cross-service mutations last so a failure rolls back the local changes.
        if (cabinChanged) {
            voyageClient.releaseCabin(oldCabinId);
            voyageClient.occupyCabin(newCabin.getCabinId());
        }

        auditService.record("BOOKING_AMENDED", "CruiseBooking");
        notificationService.notify(booking.getLeadPassengerId(),
            "Your booking " + bookingRef(booking.getBookingId()) + " for " + booking.getVoyageName()
                + " has been updated. New total " + money(booking.getTotalCost())
                + ", balance due " + money(booking.getBalanceDue()) + ".", NotificationCategory.BOOKING);
        return toResponse(booking);
    }

    // ---- helpers ----

    private VoyageInfo getVoyageOrThrow(Long voyageId) {
        try {
            return voyageClient.getVoyage(voyageId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Voyage", "id", voyageId);
        }
    }

    private CabinSnapshot getCabinOrThrow(Long cabinId) {
        try {
            return voyageClient.getCabin(cabinId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Cabin", "id", cabinId);
        }
    }

    private void assertOwner(CruiseBooking booking, Long requesterId, boolean privileged) {
        if (!privileged && !booking.getLeadPassengerId().equals(requesterId)) {
            throw new org.springframework.security.access.AccessDeniedException("This booking belongs to another passenger");
        }
    }

    private CruiseBooking findBooking(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("CruiseBooking", "id", id));
    }

    // Human-friendly booking reference, e.g. 2 -> "CL-000002".
    private String bookingRef(Long id) {
        return String.format("CL-%06d", id);
    }

    // Money formatted to 2 decimals with a currency symbol, e.g. "$1,998.00".
    private String money(java.math.BigDecimal amount) {
        if (amount == null) return "$0.00";
        return "$" + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private BookingResponse toResponse(CruiseBooking booking) {
        List<PassengerDetailResponse> passengers = passengerRepository
                .findByBookingBookingId(booking.getBookingId()).stream()
                .map(PassengerDetailResponse::from)
                .toList();
        // Names are denormalized on the booking, so no cross-service call here.
        return BookingResponse.from(booking, passengers, booking.getVoyageName(), booking.getCabinNumber());
    }

    public BookingService(CruiseBookingRepository bookingRepository, PassengerDetailRepository passengerRepository,
                          VoyageClient voyageClient, AuditService auditService, NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.passengerRepository = passengerRepository;
        this.voyageClient = voyageClient;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

}
