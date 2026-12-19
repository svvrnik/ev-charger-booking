package com.evcharger.backend.repository;

import com.evcharger.backend.entity.Charger;
import com.evcharger.backend.entity.Reservation;
import com.evcharger.backend.entity.ReservationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class ReservationRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private ChargerRepository chargerRepository;

    @Test
    void existsOverlap_returnsTrueForOverlappingActiveReservation() {
        Charger charger = chargerRepository.save(new Charger("Test A", "Center"));
        reservationRepository.save(new Reservation(
                charger, "user-1",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z")
        ));

        boolean overlaps = reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                charger.getId(),
                ReservationStatus.ACTIVE,
                Instant.parse("2027-01-10T13:00:00Z"),
                Instant.parse("2027-01-10T11:00:00Z")
        );

        assertTrue(overlaps);
    }

    @Test
    void existsOverlap_adjacentSlotsDoNotConflict() {
        Charger charger = chargerRepository.save(new Charger("Test B", "North"));
        reservationRepository.save(new Reservation(
                charger, "user-1",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T11:00:00Z")
        ));

        boolean overlaps = reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                charger.getId(),
                ReservationStatus.ACTIVE,
                Instant.parse("2027-01-10T12:00:00Z"),
                Instant.parse("2027-01-10T11:00:00Z")
        );

        assertFalse(overlaps);
    }

    @Test
    void existsOverlap_cancelledReservationDoesNotBlockSlot() {
        Charger charger = chargerRepository.save(new Charger("Test C", "South"));
        Reservation cancelled = new Reservation(
                charger, "user-1",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z")
        );
        cancelled.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(cancelled);

        boolean overlaps = reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                charger.getId(),
                ReservationStatus.ACTIVE,
                Instant.parse("2027-01-10T12:00:00Z"),
                Instant.parse("2027-01-10T10:00:00Z")
        );

        assertFalse(overlaps);
    }

    @Test
    void dbConstraint_rejectsSecondOverlappingActiveReservation() {
        Charger charger = chargerRepository.save(new Charger("Test D", "East"));
        reservationRepository.save(new Reservation(
                charger, "user-1",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z")
        ));

        Reservation duplicate = new Reservation(
                charger, "user-2",
                Instant.parse("2027-01-10T11:00:00Z"),
                Instant.parse("2027-01-10T13:00:00Z")
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> reservationRepository.save(duplicate)
        );
    }

    @Test
    void differentChargerAtSameTime_isAllowed() {
        Charger charger1 = chargerRepository.save(new Charger("Test E1", "West"));
        Charger charger2 = chargerRepository.save(new Charger("Test E2", "West"));

        reservationRepository.save(new Reservation(
                charger1, "user-1",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z")
        ));

        Reservation saved = reservationRepository.save(new Reservation(
                charger2, "user-2",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z")
        ));

        assertNotNull(saved.getId());
    }
}