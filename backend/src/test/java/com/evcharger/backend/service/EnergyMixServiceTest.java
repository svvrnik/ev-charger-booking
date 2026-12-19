package com.evcharger.backend.service;

import com.evcharger.backend.client.CarbonIntensityClient;
import com.evcharger.backend.dto.ChargingWindowDTO;
import com.evcharger.backend.dto.DailyEnergyMixDTO;
import com.evcharger.backend.dto.EnergyDTO;
import com.evcharger.backend.dto.FuelMixDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnergyMixServiceTest {

    private static final ZoneId UK_ZONE = ZoneId.of("Europe/London");

    @Mock
    private CarbonIntensityClient carbonIntensityClient;

    @InjectMocks
    private EnergyMixService energyMixService;

    @Test
    void findBestChargingWindow_selectsWindowWithHighestCleanEnergyAverage() {
        Instant base = nextHalfHour(Instant.now());

        List<EnergyDTO> mockData = List.of(
                interval(base, Map.of("wind", 10.0, "gas", 90.0)),
                interval(base.plus(30, ChronoUnit.MINUTES), Map.of("wind", 20.0, "gas", 80.0)),
                interval(base.plus(60, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(90, ChronoUnit.MINUTES), Map.of("solar", 60.0, "hydro", 20.0, "gas", 20.0)),
                interval(base.plus(120, ChronoUnit.MINUTES), Map.of("nuclear", 80.0, "gas", 20.0)),
                interval(base.plus(150, ChronoUnit.MINUTES), Map.of("biomass", 80.0, "gas", 20.0)),
                interval(base.plus(180, ChronoUnit.MINUTES), Map.of("wind", 30.0, "gas", 70.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO best = energyMixService.findBestChargingWindow(2);

        assertEquals(base.plus(60, ChronoUnit.MINUTES), best.getStartTime());
        assertEquals(base.plus(180, ChronoUnit.MINUTES), best.getEndTime());
        assertEquals(2, best.getDurationHours());
        assertEquals(80.0, best.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_allowsWindowCrossingMidnight() {
        Instant from = nextHalfHour(Instant.now());
        Instant midnight = from.plus(2, ChronoUnit.HOURS)
                .atZone(UK_ZONE)
                .toLocalDate()
                .plusDays(1)
                .atStartOfDay(UK_ZONE)
                .toInstant();

        Instant winStart = midnight.minus(60, ChronoUnit.MINUTES);
        List<EnergyDTO> mockData = List.of(
                interval(winStart.minus(60, ChronoUnit.MINUTES), Map.of("wind", 20.0, "gas", 80.0)),
                interval(winStart.minus(30, ChronoUnit.MINUTES), Map.of("wind", 20.0, "gas", 80.0)),
                interval(winStart, Map.of("wind", 90.0, "gas", 10.0)),
                interval(winStart.plus(30, ChronoUnit.MINUTES), Map.of("wind", 90.0, "gas", 10.0)),
                interval(winStart.plus(60, ChronoUnit.MINUTES), Map.of("wind", 90.0, "gas", 10.0)),
                interval(winStart.plus(90, ChronoUnit.MINUTES), Map.of("wind", 90.0, "gas", 10.0)),
                interval(winStart.plus(120, ChronoUnit.MINUTES), Map.of("wind", 20.0, "gas", 80.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO best = energyMixService.findBestChargingWindow(2);

        assertEquals(winStart, best.getStartTime());
        assertEquals(midnight.plus(60, ChronoUnit.MINUTES), best.getEndTime());
        assertEquals(90.0, best.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_usesExactHoursTimesTwoIntervalsAndSetsEndToStartPlusHours() {
        Instant base = nextHalfHour(Instant.now());
        int hours = 3;

        List<EnergyDTO> mockData = List.of(
                interval(base, Map.of("wind", 10.0, "gas", 90.0)),
                interval(base.plus(30, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(60, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(90, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(120, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(150, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(180, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0)),
                interval(base.plus(210, ChronoUnit.MINUTES), Map.of("wind", 10.0, "gas", 90.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO best = energyMixService.findBestChargingWindow(hours);

        assertEquals(base.plus(30, ChronoUnit.MINUTES), best.getStartTime());
        assertEquals(best.getStartTime().plus(hours, ChronoUnit.HOURS), best.getEndTime());
        assertEquals(hours, Duration.between(best.getStartTime(), best.getEndTime()).toHours());
        assertEquals(80.0, best.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_excludesWindowWithDataGap() {
        Instant base = nextHalfHour(Instant.now());

        List<EnergyDTO> mockData = List.of(
                interval(base, Map.of("wind", 95.0, "gas", 5.0)),
                interval(base.plus(60, ChronoUnit.MINUTES), Map.of("wind", 95.0, "gas", 5.0)),
                interval(base.plus(120, ChronoUnit.MINUTES), Map.of("wind", 60.0, "gas", 40.0)),
                interval(base.plus(150, ChronoUnit.MINUTES), Map.of("wind", 60.0, "gas", 40.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO best = energyMixService.findBestChargingWindow(1);

        assertEquals(base.plus(120, ChronoUnit.MINUTES), best.getStartTime());
        assertEquals(base.plus(180, ChronoUnit.MINUTES), best.getEndTime());
        assertEquals(60.0, best.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_onlyGappedIntervals_throwsServiceUnavailable() {
        Instant base = nextHalfHour(Instant.now());
        List<EnergyDTO> mockData = List.of(
                interval(base, Map.of("wind", 90.0, "gas", 10.0)),
                interval(base.plus(60, ChronoUnit.MINUTES), Map.of("wind", 90.0, "gas", 10.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> energyMixService.findBestChargingWindow(1)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void findBestChargingWindow_neverStartsBeforeNowAndStartsAtZeroOrThirtyMinutes() {
        Instant now = Instant.now();
        Instant nextSlot = nextHalfHour(now);

        List<EnergyDTO> mockData = List.of(
                interval(nextSlot.minus(180, ChronoUnit.MINUTES), Map.of("wind", 100.0)),
                interval(nextSlot.minus(150, ChronoUnit.MINUTES), Map.of("wind", 100.0)),
                interval(nextSlot, Map.of("wind", 40.0, "gas", 60.0)),
                interval(nextSlot.plus(30, ChronoUnit.MINUTES), Map.of("wind", 40.0, "gas", 60.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO best = energyMixService.findBestChargingWindow(1);

        assertFalse(best.getStartTime().isBefore(now));
        int minute = best.getStartTime().atZone(ZoneOffset.UTC).getMinute();
        assertTrue(minute == 0 || minute == 30);
        assertEquals(40.0, best.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_supportsBoundaryHoursOneAndSix() {
        Instant base = nextHalfHour(Instant.now());
        List<EnergyDTO> mockData = new ArrayList<>();

        for (int i = 0; i < 14; i++) {
            double wind;
            if (i < 2) {
                wind = 10.0;
            } else if (i == 4 || i == 5) {
                wind = 95.0;
            } else {
                wind = 80.0;
            }
            mockData.add(interval(base.plus(i * 30L, ChronoUnit.MINUTES), Map.of("wind", wind, "gas", 100.0 - wind)));
        }

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ChargingWindowDTO oneHour = energyMixService.findBestChargingWindow(1);
        assertEquals(base.plus(120, ChronoUnit.MINUTES), oneHour.getStartTime());
        assertEquals(base.plus(180, ChronoUnit.MINUTES), oneHour.getEndTime());
        assertEquals(95.0, oneHour.getCleanEnergyPercentage(), 0.001);

        ChargingWindowDTO sixHours = energyMixService.findBestChargingWindow(6);
        assertEquals(base.plus(60, ChronoUnit.MINUTES), sixHours.getStartTime());
        assertEquals(base.plus(420, ChronoUnit.MINUTES), sixHours.getEndTime());

        assertEquals(82.5, sixHours.getCleanEnergyPercentage(), 0.001);
    }

    @Test
    void findBestChargingWindow_notEnoughData_throwsServiceUnavailable() {
        Instant base = nextHalfHour(Instant.now());
        List<EnergyDTO> mockData = List.of(
                interval(base, Map.of("wind", 50.0, "gas", 50.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> energyMixService.findBestChargingWindow(3)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }

    @Test
    void calculateCleanEnergyMixForThreeDays_calculatesFuelAveragesAndOnlyCleanSum() {
        LocalDate today = LocalDate.now(UK_ZONE);
        Instant day0 = today.atStartOfDay(UK_ZONE).toInstant();

        List<EnergyDTO> mockData = List.of(
                interval(day0, Map.of(
                        "biomass", 10.0,
                        "nuclear", 20.0,
                        "hydro", 5.0,
                        "wind", 15.0,
                        "solar", 10.0,
                        "gas", 20.0,
                        "coal", 10.0,
                        "imports", 5.0,
                        "other", 5.0
                )),
                interval(day0.plus(30, ChronoUnit.MINUTES), Map.of(
                        "biomass", 0.0,
                        "nuclear", 10.0,
                        "hydro", 5.0,
                        "wind", 25.0,
                        "solar", 0.0,
                        "gas", 30.0,
                        "coal", 10.0,
                        "imports", 15.0,
                        "other", 5.0
                ))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        DailyEnergyMixDTO firstDay = energyMixService.calculateCleanEnergyMixForThreeDays().get(0);

        assertEquals(50.0, firstDay.getCleanEnergyPercent(), 0.001);
        assertEquals(5.0, firstDay.getAverageFuelMix().get("biomass"), 0.001);
        assertEquals(15.0, firstDay.getAverageFuelMix().get("nuclear"), 0.001);
        assertEquals(5.0, firstDay.getAverageFuelMix().get("hydro"), 0.001);
        assertEquals(20.0, firstDay.getAverageFuelMix().get("wind"), 0.001);
        assertEquals(5.0, firstDay.getAverageFuelMix().get("solar"), 0.001);
        assertEquals(25.0, firstDay.getAverageFuelMix().get("gas"), 0.001);
        assertEquals(10.0, firstDay.getAverageFuelMix().get("coal"), 0.001);
        assertEquals(10.0, firstDay.getAverageFuelMix().get("imports"), 0.001);
        assertEquals(5.0, firstDay.getAverageFuelMix().get("other"), 0.001);
    }

    @Test
    void calculateCleanEnergyMixForThreeDays_returnsThreeDaysAndNullForEmptyDay() {
        LocalDate today = LocalDate.now(UK_ZONE);
        Instant day0 = today.atStartOfDay(UK_ZONE).toInstant();
        Instant day1 = today.plusDays(1).atStartOfDay(UK_ZONE).toInstant();

        List<EnergyDTO> mockData = List.of(
                interval(day0, Map.of("wind", 60.0, "gas", 40.0)),
                interval(day1, Map.of("nuclear", 75.0, "coal", 25.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        List<DailyEnergyMixDTO> result = energyMixService.calculateCleanEnergyMixForThreeDays();

        assertEquals(3, result.size());
        assertEquals(today, result.get(0).getDate());
        assertEquals(today.plusDays(1), result.get(1).getDate());
        assertEquals(today.plusDays(2), result.get(2).getDate());
        assertNull(result.get(2).getCleanEnergyPercent());
        assertTrue(result.get(2).getAverageFuelMix().isEmpty());
    }

    @Test
    void calculateCleanEnergyMixForThreeDays_incompleteDayAveragesAvailableIntervals() {
        LocalDate today = LocalDate.now(UK_ZONE);
        Instant day0 = today.atStartOfDay(UK_ZONE).toInstant();

        List<EnergyDTO> mockData = List.of(
                interval(day0, Map.of("wind", 40.0, "gas", 60.0)),
                interval(day0.plus(30, ChronoUnit.MINUTES), Map.of("wind", 80.0, "gas", 20.0))
        );

        when(carbonIntensityClient.getCarbonIntensity(any(), any())).thenReturn(mockData);

        DailyEnergyMixDTO day = energyMixService.calculateCleanEnergyMixForThreeDays().get(0);

        assertEquals(60.0, day.getCleanEnergyPercent(), 0.001);
        assertEquals(60.0, day.getAverageFuelMix().get("wind"), 0.001);
        assertEquals(40.0, day.getAverageFuelMix().get("gas"), 0.001);
    }

    private static EnergyDTO interval(Instant from, Map<String, Double> fuels) {
        EnergyDTO dto = new EnergyDTO();
        dto.setFrom(from);
        dto.setTo(from.plus(30, ChronoUnit.MINUTES));
        dto.setGenerationmix(fuels.entrySet().stream().map(entry -> {
            FuelMixDTO fuel = new FuelMixDTO();
            fuel.setFuel(entry.getKey());
            fuel.setPerc(entry.getValue());
            return fuel;
        }).toList());
        return dto;
    }

    private static Instant nextHalfHour(Instant t) {
        long step = 30 * 60;
        long s = t.getEpochSecond() + (t.getNano() > 0 ? 1 : 0);
        return Instant.ofEpochSecond(((s + step - 1) / step) * step);
    }
}