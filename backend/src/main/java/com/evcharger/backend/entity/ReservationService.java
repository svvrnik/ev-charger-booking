package com.evcharger.backend.entity;

import com.evcharger.backend.dto.ReservationResponseDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class ReservationService {
    private final ReservationRepository reservationRepository;
    private final ChargerRepository chargerRepository;

    public ReservationService(ReservationRepository reservationRepository, ChargerRepository chargerRepository) {
        this.reservationRepository = reservationRepository;
        this.chargerRepository = chargerRepository;
    }

    public ReservationResponseDTO createReservation(Long chargerId, String userId, Instant startTime, int durationHours) {
        if (!startTime.truncatedTo(ChronoUnit.HOURS).equals(startTime)) {
            throw new IllegalArgumentException("Reservation must start on a full hour");
        }
        if (startTime.isBefore(Instant.now())) {
            throw new IllegalArgumentException("Reservation cannot start in the past");
        }
        if (durationHours < 1 || durationHours > 6) {
            throw new IllegalArgumentException("Reservation duration must be between 1 and 6 hours");
        }

        Instant endTime = startTime.plus(durationHours, ChronoUnit.HOURS);

        Charger charger = chargerRepository.findById(chargerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Charger not found"));

        boolean overlaps = reservationRepository.existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(
                chargerId, ReservationStatus.ACTIVE, endTime, startTime
        );
        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This charger is already reserved in the selected time slot");
        }

        Reservation reservation = new Reservation(charger, userId, startTime, endTime);
        Reservation saved = reservationRepository.save(reservation);
        return ReservationResponseDTO.fromEntity(saved);
    }
}
