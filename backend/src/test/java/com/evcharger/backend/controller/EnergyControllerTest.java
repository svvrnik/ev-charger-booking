package com.evcharger.backend.controller;

import com.evcharger.backend.dto.ChargingWindowDTO;
import com.evcharger.backend.service.EnergyMixService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EnergyController.class)
class EnergyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EnergyMixService energyMixService;

    @Test
    void getChargingWindow_hoursZeroAndSeven_returns400() throws Exception {
        mockMvc.perform(get("/api/charging-window").param("hours", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        mockMvc.perform(get("/api/charging-window").param("hours", "7"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        verifyNoInteractions(energyMixService);
    }

    @Test
    void getChargingWindow_hoursThree_returns200() throws Exception {
        ChargingWindowDTO dto = new ChargingWindowDTO(
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T13:00:00Z"),
                3,
                74.5
        );
        when(energyMixService.findBestChargingWindow(3)).thenReturn(dto);

        mockMvc.perform(get("/api/charging-window").param("hours", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("2027-01-10T10:00:00Z"))
                .andExpect(jsonPath("$.endTime").value("2027-01-10T13:00:00Z"))
                .andExpect(jsonPath("$.durationHours").value(3))
                .andExpect(jsonPath("$.cleanEnergyPercentage").value(74.5));
    }
}