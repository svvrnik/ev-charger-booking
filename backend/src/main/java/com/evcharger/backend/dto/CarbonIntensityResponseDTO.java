package com.evcharger.backend.dto;

import lombok.Data;

import java.util.List;

@Data
public class CarbonIntensityResponseDTO {
    private List<EnergyDTO> data;
}
