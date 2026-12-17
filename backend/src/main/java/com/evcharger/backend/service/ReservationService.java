package com.evcharger.backend.service;

import com.evcharger.backend.dto.ChargerDTO;
import com.evcharger.backend.dto.ReservationResponseDTO;
import com.evcharger.backend.entity.*;
import com.evcharger.backend.repository.ChargerRepository;
import com.evcharger.backend.repository.ReservationRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class ReservationService {
    private final ReservationRepository reservationRepository;
    private final ChargerRepository chargerRepository;

    public ReservationService(ReservationRepository reservationRepository, ChargerRepository chargerRepository) {
        this.reservationRepository = reservationRepository;
        this.chargerRepository = chargerRepository;
    }

    @Transactional
    public ReservationResponseDTO createReservation(Long chargerId, String userId, Instant startTime, int durationHours) {
        Instant truncated = startTime.truncatedTo(ChronoUnit.MINUTES);
        long minute = startTime.atZone(ZoneOffset.UTC).getMinute();
        if (!truncated.equals(startTime) || (minute != 0 && minute != 30)) {
            throw new IllegalArgumentException("Reservation must start at :00 or :30");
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

    @Transactional
    public void cancelReservation(Long reservationId, String userId){
        Reservation foundReservation = reservationRepository.findById(reservationId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found")
        );

        if(!foundReservation.getUserId().equals(userId)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel yours reservations");
        }
        foundReservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(foundReservation);
    }

    @Transactional
    public List<ReservationResponseDTO> getUserReservations(String userId) {
        return reservationRepository.findByUserIdOrderByStartTimeAsc(userId).stream().map(ReservationResponseDTO::fromEntity).toList();
    }

    @Transactional
    public List<ReservationResponseDTO> getActiveReservations() {
        return reservationRepository.findByStatusOrderByStartTimeAsc(ReservationStatus.ACTIVE).stream().map(ReservationResponseDTO::fromEntity).toList();
    }

    @Transactional
    public List<ChargerDTO> getAllChargers() {
        return chargerRepository.findAll().stream().map(ChargerDTO::fromEntity).toList();
    }
}
