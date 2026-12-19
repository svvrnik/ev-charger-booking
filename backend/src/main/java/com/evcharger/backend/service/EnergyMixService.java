package com.evcharger.backend.service;

import com.evcharger.backend.client.CarbonIntensityClient;
import com.evcharger.backend.dto.ChargingWindowDTO;
import com.evcharger.backend.dto.DailyEnergyMixDTO;
import com.evcharger.backend.dto.EnergyDTO;
import com.evcharger.backend.dto.FuelMixDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EnergyMixService {
    private final CarbonIntensityClient carbonIntensityClient;
    private static final Set<String> CLEAN_FUELS = Set.of("biomass", "nuclear", "hydro", "wind", "solar");
    private static  final ZoneId UK_ZONE = ZoneId.of("Europe/London");
    public EnergyMixService(CarbonIntensityClient carbonIntensityClient) {
        this.carbonIntensityClient = carbonIntensityClient;
    }

    public List<DailyEnergyMixDTO> calculateCleanEnergyMixForThreeDays(){
        Instant from = LocalDate.now(UK_ZONE).atStartOfDay(UK_ZONE).toInstant();
        Instant to = LocalDate.now(UK_ZONE).atStartOfDay(UK_ZONE).plusDays(3).toInstant();

        List<EnergyDTO> data = carbonIntensityClient.getCarbonIntensity(from, to);
        Map<LocalDate, List<EnergyDTO>> intervalsByDay = data.stream()
                .filter(dto -> !dto.getFrom().isBefore(from) && dto.getFrom().isBefore(to))
                .sorted(Comparator.comparing(EnergyDTO::getFrom))
                .collect(Collectors.groupingBy(
                        dto -> dto.getFrom().atZone(UK_ZONE).toLocalDate()
                ));
        LocalDate today = LocalDate.now(UK_ZONE).atStartOfDay(UK_ZONE).toLocalDate();
        List<DailyEnergyMixDTO> dtoForDays = new ArrayList<>();
        for(int i=0; i<3; i++){
            DailyEnergyMixDTO dailyEnergyMix = calculateForOneDay(today.plusDays(i), intervalsByDay.getOrDefault(today.plusDays(i), List.of()));
            dtoForDays.add(dailyEnergyMix);
        }

        return dtoForDays;
    }

    private DailyEnergyMixDTO calculateForOneDay(LocalDate date, List<EnergyDTO> dayIntervals){
        int intervals = dayIntervals.size();
        int expectedIntervals = expectedIntervalsFor(date);
        if(intervals==0){
            return new DailyEnergyMixDTO(date, null, Map.of(), 0, expectedIntervals);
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
        return new DailyEnergyMixDTO(date, cleanEnergySum, averageForFuels, intervals, expectedIntervals);
    }

    private static Instant ceilToHalfHour(Instant t) {
        long step = 30 * 60;
        long s = t.getEpochSecond();
        return Instant.ofEpochSecond(((s + step - 1) / step) * step);
    }

    public ChargingWindowDTO findBestChargingWindow(int hours){
        Instant from = ceilToHalfHour(Instant.now());
        Instant to = from.plus(48, ChronoUnit.HOURS);
        List<EnergyDTO> data = carbonIntensityClient.getCarbonIntensity(from,to).stream()
                .filter(dto -> !dto.getFrom().isBefore(from) && dto.getFrom().isBefore(to))
                .sorted(Comparator.comparing(EnergyDTO::getFrom)).
                toList();
        int windowSize = hours*2;
        if(data.size()<windowSize){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "There is not enough data for selected charging window");
        }
        double bestPercentage = -1.0;
        Instant bestStart = null;
        Instant bestEnd = null;
        for(int i=0; i<=data.size()-windowSize; i++){
            List<EnergyDTO> window = data.subList(i,i+windowSize);
            boolean haveRestInterval = false;
            for(int j=0; j<window.size()-1; j++){
                if(!window.get(j).getTo().equals(window.get(j+1).getFrom())){ //cannot be sth like: 10:00-10:30 and then 11:00-11:30
                    haveRestInterval = true;
                    break;
                }
            }
            if(!haveRestInterval){
                Double averageCleanEnergyPercent = calculateAverageCleanEnergyPercentForWindow(window); //average clean energy in this window
                if(averageCleanEnergyPercent > bestPercentage){
                    bestPercentage = averageCleanEnergyPercent;
                    bestStart = window.get(0).getFrom();
                    bestEnd = window.get(window.size()-1).getTo();
                }
            }
        }
        if (bestStart == null || bestEnd == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No continuous charging window found");
        }
        return new ChargingWindowDTO(bestStart, bestEnd, hours, bestPercentage);
    }
    private Double calculateAverageCleanEnergyPercentForWindow(List<EnergyDTO> window){
        double averageCleanEnergyPercent = 0.0;
        for(EnergyDTO energy: window) {
            for (FuelMixDTO fuel : energy.getGenerationmix()) {
                String fuelName = fuel.getFuel();
                if (CLEAN_FUELS.contains(fuelName)) {
                    averageCleanEnergyPercent += fuel.getPerc();
                }
            }
        }
        averageCleanEnergyPercent = averageCleanEnergyPercent/window.size();
        return averageCleanEnergyPercent;
    }

    private int expectedIntervalsFor(LocalDate date) {
        Instant start = date.atStartOfDay(UK_ZONE).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(UK_ZONE).toInstant();
        return (int) (Duration.between(start, end).toMinutes() / 30);
    }
}
