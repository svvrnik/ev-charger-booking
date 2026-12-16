package com.evcharger.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;

@Data
public class CreateReservationRequestDTO {

    @NotNull(message = "Charger ID is required")
    private Long chargerId;

    @NotNull(message = "Start time is required")
    private Instant startTime;

    @Min(value = 1, message = "Duration must be at least 1 hour")
    @Max(value = 6, message = "Duration cannot exceed 6 hours")
    private int durationHours;
}