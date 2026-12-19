package com.evcharger.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;
import java.util.Map;

@Data
@AllArgsConstructor
public class DailyEnergyMixDTO {
    private LocalDate date;
    private Double cleanEnergyPercent;
    private Map<String, Double> averageFuelMix;
    private int intervalCount;
    private int expectedIntervalCount;
}
