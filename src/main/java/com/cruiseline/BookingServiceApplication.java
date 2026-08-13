package com.cruiseline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Booking microservice — owns bookings and passenger details.
 *
 * @EnableFeignClients turns the @FeignClient interfaces (VoyageClient,
 * NotificationClient) into working HTTP clients that call other services
 * through Eureka. Registers as BOOKING-SERVICE; gateway routes /api/bookings/**.
 */
@SpringBootApplication
@EnableJpaAuditing
@EnableFeignClients
public class BookingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(BookingServiceApplication.class, args);
    }
}
