package com.evcharger.backend.controller;

import com.evcharger.backend.dto.ChargingWindowDTO;
import com.evcharger.backend.dto.DailyEnergyMixDTO;
import com.evcharger.backend.service.EnergyMixService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.repository.query.Param;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Validated
public class EnergyController {
    private final EnergyMixService energyMixService;

    public EnergyController(EnergyMixService energyMixService) {
        this.energyMixService = energyMixService;
    }

    @GetMapping("/energy-mix")
    public List<DailyEnergyMixDTO> getEnergyMix(){
        return energyMixService.calculateCleanEnergyMixForThreeDays();
    }

    @GetMapping("/charging-window")
    public ChargingWindowDTO getChargingWindow(@RequestParam @Min(1) @Max(6) int hours){
        return energyMixService.findBestChargingWindow(hours);
    }
}
