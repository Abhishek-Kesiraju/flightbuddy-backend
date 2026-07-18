package com.flightbuddy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * FlightBuddy backend entry point.
 *
 * Spring Modulith module boundaries are declared per top-level package under
 * com.flightbuddy.* (identity, profile, flight, trip, matching, booking,
 * points, messaging, safety, admin). See SDS section 2.2 for responsibilities
 * and section 1.1 for the modulith-first design rationale.
 */
@SpringBootApplication
public class FlightBuddyApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlightBuddyApplication.class, args);
    }
}
