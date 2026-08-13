package com.cruiseline.modules.booking.client.dto;

import java.math.BigDecimal;

/**
 * One-shot snapshot of a cabin plus the bits of its category that booking's
 * business rules need (max occupancy, remaining availability, price). Statuses
 * are plain Strings to keep booking-service decoupled from voyage's enums.
 */
public class CabinSnapshot {
    private Long cabinId;
    private String cabinNumber;
    private String cabinStatus;     // e.g. "AVAILABLE", "OCCUPIED"
    private Long categoryId;
    private Integer maxOccupancy;
    private Integer availableCabins;
    private BigDecimal basePrice;

    public CabinSnapshot() {
    }

    public Long getCabinId() {
        return cabinId;
    }

    public String getCabinNumber() {
        return cabinNumber;
    }

    public String getCabinStatus() {
        return cabinStatus;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public Integer getMaxOccupancy() {
        return maxOccupancy;
    }

    public Integer getAvailableCabins() {
        return availableCabins;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setCabinId(Long cabinId) {
        this.cabinId = cabinId;
    }

    public void setCabinNumber(String cabinNumber) {
        this.cabinNumber = cabinNumber;
    }

    public void setCabinStatus(String cabinStatus) {
        this.cabinStatus = cabinStatus;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public void setMaxOccupancy(Integer maxOccupancy) {
        this.maxOccupancy = maxOccupancy;
    }

    public void setAvailableCabins(Integer availableCabins) {
        this.availableCabins = availableCabins;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice;
    }
}
