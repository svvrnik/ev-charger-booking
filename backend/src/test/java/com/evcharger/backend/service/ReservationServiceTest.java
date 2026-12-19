package com.evcharger.backend.service;

import com.evcharger.backend.dto.ReservationResponseDTO;
import com.evcharger.backend.entity.Charger;
import com.evcharger.backend.entity.Reservation;
import com.evcharger.backend.entity.ReservationStatus;
import com.evcharger.backend.repository.ChargerRepository;
import com.evcharger.backend.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private ChargerRepository chargerRepository;

    @InjectMocks
    private ReservationService reservationService;

    @Test
    void createReservation_validInput_setsEndTimeAndActiveStatus() {
        Charger charger = charger(1L, "Station A");
        Instant start = futureHalfHour(2);

        when(chargerRepository.findById(1L)).thenReturn(Optional.of(charger));
        when(reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                1L, ReservationStatus.ACTIVE, start.plus(2, ChronoUnit.HOURS), start
        )).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> {
            Reservation r = inv.getArgument(0);
            r.setId(10L);
            return r;
        });

        ReservationResponseDTO response = reservationService.createReservation(1L, "user-1", start, 2);

        assertEquals(10L, response.getId());
        assertEquals(1L, response.getChargerId());
        assertEquals("Station A", response.getChargerName());
        assertEquals(start, response.getStartTime());
        assertEquals(start.plus(2, ChronoUnit.HOURS), response.getEndTime());
        assertEquals(ReservationStatus.ACTIVE, response.getStatus());
    }

    @Test
    void createReservation_queriesRepositoryWithActiveStatusAndExactBoundaries() {
        Charger charger = charger(1L, "Station A");
        Instant start = futureHalfHour(2);
        Instant expectedEnd = start.plus(3, ChronoUnit.HOURS);

        when(chargerRepository.findById(1L)).thenReturn(Optional.of(charger));
        when(reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                anyLong(), any(), any(), any()
        )).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

        reservationService.createReservation(1L, "user-1", start, 3);

        ArgumentCaptor<Long> chargerCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<ReservationStatus> statusCaptor = ArgumentCaptor.forClass(ReservationStatus.class);
        ArgumentCaptor<Instant> newEndCaptor = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> newStartCaptor = ArgumentCaptor.forClass(Instant.class);

        verify(reservationRepository).existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                chargerCaptor.capture(),
                statusCaptor.capture(),
                newEndCaptor.capture(),
                newStartCaptor.capture()
        );

        assertEquals(1L, chargerCaptor.getValue());
        assertEquals(ReservationStatus.ACTIVE, statusCaptor.getValue());
        assertEquals(expectedEnd, newEndCaptor.getValue());
        assertEquals(start, newStartCaptor.getValue());
    }

    @Test
    void createReservation_pastStartTime_throwsIllegalArgument() {
        Instant past = nextHalfHour(Instant.now()).minus(2, ChronoUnit.HOURS);

        assertThrows(
                IllegalArgumentException.class,
                () -> reservationService.createReservation(1L, "user-1", past, 2)
        );
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void createReservation_overlappingSlot_throwsConflict() {
        Charger charger = charger(1L, "Station A");
        Instant start = futureHalfHour(2);

        when(chargerRepository.findById(1L)).thenReturn(Optional.of(charger));
        when(reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                1L, ReservationStatus.ACTIVE, start.plus(2, ChronoUnit.HOURS), start
        )).thenReturn(true);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(1L, "user-1", start, 2)
        );
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void createReservation_startNotOnHalfHour_throwsIllegalArgument() {
        Instant quarterHour = futureHalfHour(2).plus(15, ChronoUnit.MINUTES);
        Instant withSeconds = futureHalfHour(2).plus(5, ChronoUnit.SECONDS);

        assertThrows(IllegalArgumentException.class,
                () -> reservationService.createReservation(1L, "user-1", quarterHour, 2));
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.createReservation(1L, "user-1", withSeconds, 2));
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void createReservation_invalidDuration_throwsIllegalArgument() {
        Instant start = futureHalfHour(2);

        assertThrows(IllegalArgumentException.class,
                () -> reservationService.createReservation(1L, "user-1", start, 0));
        assertThrows(IllegalArgumentException.class,
                () -> reservationService.createReservation(1L, "user-1", start, 7));
        verifyNoInteractions(reservationRepository);
    }

    @Test
    void createReservation_unknownCharger_throwsNotFound() {
        Instant start = futureHalfHour(2);
        when(chargerRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.createReservation(99L, "user-1", start, 2)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void cancelReservation_ownReservation_setsStatusCancelled() {
        Charger charger = charger(1L, "Station A");
        Instant start = futureHalfHour(2);
        Reservation existing = new Reservation(charger, "user-1", start, start.plus(2, ChronoUnit.HOURS));
        existing.setId(5L);

        when(reservationRepository.findById(5L)).thenReturn(Optional.of(existing));

        reservationService.cancelReservation(5L, "user-1");

        assertEquals(ReservationStatus.CANCELLED, existing.getStatus());
        verify(reservationRepository).save(existing);
    }

    @Test
    void cancelReservation_otherUsersReservation_throwsForbiddenAndKeepsStatus() {
        Charger charger = charger(1L, "Station A");
        Instant start = futureHalfHour(2);
        Reservation existing = new Reservation(charger, "user-1", start, start.plus(2, ChronoUnit.HOURS));
        existing.setId(5L);

        when(reservationRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.cancelReservation(5L, "user-2")
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals(ReservationStatus.ACTIVE, existing.getStatus());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void cancelReservation_notFound_throwsNotFound() {
        when(reservationRepository.findById(404L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> reservationService.cancelReservation(404L, "user-1")
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    private static Charger charger(Long id, String name) {
        Charger charger = new Charger(name, "Center");
        charger.setId(id);
        return charger;
    }

    private static Instant futureHalfHour(int hoursAhead) {
        return nextHalfHour(Instant.now()).plus(hoursAhead, ChronoUnit.HOURS);
    }

    private static Instant nextHalfHour(Instant t) {
        long step = 30 * 60;
        long s = t.getEpochSecond() + (t.getNano() > 0 ? 1 : 0);
        return Instant.ofEpochSecond(((s + step - 1) / step) * step);
    }
}