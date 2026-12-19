package com.evcharger.backend.controller;

import com.evcharger.backend.dto.ReservationResponseDTO;
import com.evcharger.backend.entity.ReservationStatus;
import com.evcharger.backend.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReservationController.class)
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService reservationService;

    @Test
    void createReservation_validRequest_returns201AndJson() throws Exception {
        Instant start = Instant.parse("2027-01-10T10:00:00Z");
        Instant end = Instant.parse("2027-01-10T12:00:00Z");
        ReservationResponseDTO dto = new ReservationResponseDTO(
                10L, 1L, "Station A", start, end, ReservationStatus.ACTIVE
        );

        when(reservationService.createReservation(1L, "user-1", start, 2)).thenReturn(dto);

        mockMvc.perform(post("/api/reservations")
                        .header("X-User-Id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2027-01-10T10:00:00Z",
                                  "durationHours": 2
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.chargerId").value(1))
                .andExpect(jsonPath("$.chargerName").value("Station A"))
                .andExpect(jsonPath("$.startTime").value("2027-01-10T10:00:00Z"))
                .andExpect(jsonPath("$.endTime").value("2027-01-10T12:00:00Z"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createReservation_whenServiceThrowsConflict_returns409WithDetail() throws Exception {
        when(reservationService.createReservation(eq(1L), eq("user-1"), any(), eq(2)))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This charger is already reserved in the selected time slot"
                ));

        mockMvc.perform(post("/api/reservations")
                        .header("X-User-Id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2027-01-10T10:00:00Z",
                                  "durationHours": 2
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This charger is already reserved in the selected time slot"));
    }

    @Test
    void createReservation_whenDataIntegrityViolation_returns409() throws Exception {
        when(reservationService.createReservation(eq(1L), eq("user-1"), any(), eq(2)))
                .thenThrow(new DataIntegrityViolationException("overlap"));

        mockMvc.perform(post("/api/reservations")
                        .header("X-User-Id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2027-01-10T10:00:00Z",
                                  "durationHours": 2
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void getActiveReservations_doesNotExposeUserId() throws Exception {
        ReservationResponseDTO dto = new ReservationResponseDTO(
                10L, 1L, "Station A",
                Instant.parse("2027-01-10T10:00:00Z"),
                Instant.parse("2027-01-10T12:00:00Z"),
                ReservationStatus.ACTIVE
        );
        when(reservationService.getActiveReservations()).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/reservations/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].userId").doesNotExist());
    }

    @Test
    void createReservation_missingUserIdHeader_returns400() throws Exception {
        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2027-01-10T10:00:00Z",
                                  "durationHours": 2
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(reservationService);
    }

    @Test
    void createReservation_durationSeven_returns400WithDetail() throws Exception {
        mockMvc.perform(post("/api/reservations")
                        .header("X-User-Id", "user-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chargerId": 1,
                                  "startTime": "2027-01-10T10:00:00Z",
                                  "durationHours": 7
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isNotEmpty());

        verifyNoInteractions(reservationService);
    }

    @Test
    void deleteReservation_validOwner_returns204() throws Exception {
        mockMvc.perform(delete("/api/reservations/5")
                        .header("X-User-Id", "user-1"))
                .andExpect(status().isNoContent());

        verify(reservationService).cancelReservation(5L, "user-1");
    }

    @Test
    void deleteReservation_whenServiceThrowsForbidden_returns403() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own reservations"))
                .when(reservationService).cancelReservation(5L, "user-2");

        mockMvc.perform(delete("/api/reservations/5")
                        .header("X-User-Id", "user-2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }
}