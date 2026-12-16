package com.evcharger.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

@Data
@AllArgsConstructor
public class ChargingWindowDTO {
    private Instant startTime;
    private Instant endTime;
    private int durationHours;
    private double cleanEnergyPercentage;
}
