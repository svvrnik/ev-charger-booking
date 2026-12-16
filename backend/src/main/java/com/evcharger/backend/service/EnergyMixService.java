package com.evcharger.backend.service;

import com.evcharger.backend.client.CarbonIntensityClient;
import com.evcharger.backend.dto.DailyEnergyMixDTO;
import com.evcharger.backend.dto.EnergyDTO;
import com.evcharger.backend.dto.FuelMixDTO;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EnergyMixService {
    private final CarbonIntensityClient carbonIntensityClient;
    private static final Set<String> CLEAN_FUELS = Set.of("biomass", "nuclear", "hydro", "wind", "solar");

    public EnergyMixService(CarbonIntensityClient carbonIntensityClient) {
        this.carbonIntensityClient = carbonIntensityClient;
    }

    public List<DailyEnergyMixDTO> calculateCleanEnergyMixForThreeDays(){
        ZoneId ukZone = ZoneId.of("Europe/London");
        Instant from = LocalDate.now(ukZone).atStartOfDay(ukZone).toInstant();
        Instant to = LocalDate.now(ukZone).atStartOfDay(ukZone).plusDays(3).toInstant();

        List<EnergyDTO> data = carbonIntensityClient.getCarbonIntensity(from, to);
        Map<LocalDate, List<EnergyDTO>> intervalsByDay = data.stream()
                .filter(dto -> !dto.getFrom().isBefore(from) && dto.getFrom().isBefore(to))
                .sorted(Comparator.comparing(EnergyDTO::getFrom))
                .collect(Collectors.groupingBy(
                        dto -> dto.getFrom().atZone(ukZone).toLocalDate()
                ));
        LocalDate today = LocalDate.now(ukZone).atStartOfDay(ukZone).toLocalDate();
        List<DailyEnergyMixDTO> dtoForDays = new ArrayList<>();
        for(int i=0; i<3; i++){
            DailyEnergyMixDTO dailyEnergyMix = calculateForOneDay(today.plusDays(i), intervalsByDay.getOrDefault(today.plusDays(i), List.of()));
            dtoForDays.add(dailyEnergyMix);
        }

        return dtoForDays;
    }

    private DailyEnergyMixDTO calculateForOneDay(LocalDate date, List<EnergyDTO> dayIntervals){
        int intervals = dayIntervals.size();
        if(intervals==0){
            return new DailyEnergyMixDTO(date, 0.0, Map.of());
        }

        Map<String, Double> sumForFuels = new HashMap<>();

        for(EnergyDTO interval: dayIntervals){
            for(FuelMixDTO mix: interval.getGenerationmix()){
                String fuelName = mix.getFuel();
                double currentSum = sumForFuels.getOrDefault(fuelName, 0.0);
                sumForFuels.put(fuelName, currentSum+mix.getPerc());
            }
        }

        Map<String, Double> averageForFuels = new HashMap<>();
        double cleanEnergySum = 0.0;
        for(String fuel: sumForFuels.keySet()){
            Double sumForFuel = sumForFuels.get(fuel);
            Double averageForFuel = sumForFuel/intervals;
            averageForFuels.put(fuel, averageForFuel);
        }
        for(String fuel: averageForFuels.keySet()){
            if(CLEAN_FUELS.contains(fuel)){
                cleanEnergySum+=averageForFuels.get(fuel);
            }
        }
        return new DailyEnergyMixDTO(date, cleanEnergySum, averageForFuels);
    }
}
