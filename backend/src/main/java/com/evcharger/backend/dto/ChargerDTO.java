package com.evcharger.backend.dto;

import com.evcharger.backend.entity.Charger;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ChargerDTO {
    private Long id;
    private String name;
    private String location;

    public static ChargerDTO fromEntity(Charger charger) {
        return new ChargerDTO(charger.getId(), charger.getName(), charger.getLocation());
    }
}
