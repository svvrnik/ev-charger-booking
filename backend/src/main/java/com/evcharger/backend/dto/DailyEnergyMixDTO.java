package com.evcharger.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;
import java.util.Map;

@Data
@AllArgsConstructor
public class DailyEnergyMixDTO {
    LocalDate date;
    Double cleanEnergyPercent;
    Map<String, Double> averageFuelMix;
}
