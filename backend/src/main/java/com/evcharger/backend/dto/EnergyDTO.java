package com.evcharger.backend.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class EnergyDTO {
    private Instant from;
    private Instant to;
    private List<FuelMixDTO> generationmix;
}
