package com.cruiseline.modules.booking.client.dto;

/**
 * Minimal voyage info booking needs from voyage-service. Status is a plain
 * String (e.g. "OPEN") so booking-service stays decoupled from voyage's enums.
 */
public class VoyageInfo {
    private Long voyageId;
    private String voyageName;
    private String status;

    public VoyageInfo() {
    }

    public Long getVoyageId() {
        return voyageId;
    }

    public String getVoyageName() {
        return voyageName;
    }

    public String getStatus() {
        return status;
    }

    public void setVoyageId(Long voyageId) {
        this.voyageId = voyageId;
    }

    public void setVoyageName(String voyageName) {
        this.voyageName = voyageName;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
