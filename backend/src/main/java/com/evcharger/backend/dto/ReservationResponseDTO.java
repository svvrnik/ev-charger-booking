package com.evcharger.backend.dto;

import com.evcharger.backend.entity.Reservation;
import com.evcharger.backend.entity.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

@Data
@AllArgsConstructor
public class ReservationResponseDTO {
    private Long id;
    private Long chargerId;
    private String chargerName;
    private String userId;
    private Instant startTime;
    private Instant endTime;
    private ReservationStatus status;

    public static ReservationResponseDTO fromEntity(Reservation reservation) {
        return new ReservationResponseDTO(
                reservation.getId(),
                reservation.getCharger().getId(),
                reservation.getCharger().getName(),
                reservation.getUserId(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getStatus()
        );
    }
}