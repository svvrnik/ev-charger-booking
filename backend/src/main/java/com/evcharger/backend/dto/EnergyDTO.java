package com.evcharger.backend.dto;

import lombok.Data;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;
import java.util.List;

@Data
public class EnergyDTO {
    @JsonDeserialize(using = ApiInstantDeserializer.class)
    private Instant from;
    @JsonDeserialize(using = ApiInstantDeserializer.class)
    private Instant to;
    private List<FuelMixDTO> generationmix;
}
