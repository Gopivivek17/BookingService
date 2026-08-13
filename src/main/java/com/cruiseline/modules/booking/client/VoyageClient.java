package com.cruiseline.modules.booking.client;

import com.cruiseline.modules.booking.client.dto.CabinSnapshot;
import com.cruiseline.modules.booking.client.dto.VoyageInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Declarative HTTP client to voyage-service. "VOYAGE-SERVICE" is resolved
 * through Eureka, so we never hard-code a host/port. These hit the internal
 * endpoints voyage-service exposes for other services.
 */
@FeignClient(name = "VOYAGE-SERVICE")
public interface VoyageClient {

    @GetMapping("/api/voyages/internal/voyages/{voyageId}")
    VoyageInfo getVoyage(@PathVariable("voyageId") Long voyageId);

    @GetMapping("/api/voyages/internal/cabins/{cabinId}")
    CabinSnapshot getCabin(@PathVariable("cabinId") Long cabinId);

    /** Mark a cabin OCCUPIED and decrement its category's availability. */
    @PostMapping("/api/voyages/internal/cabins/{cabinId}/occupy")
    void occupyCabin(@PathVariable("cabinId") Long cabinId);

    /** Mark a cabin AVAILABLE and restore its category's availability. */
    @PostMapping("/api/voyages/internal/cabins/{cabinId}/release")
    void releaseCabin(@PathVariable("cabinId") Long cabinId);
}
