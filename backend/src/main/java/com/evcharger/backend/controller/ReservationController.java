package com.evcharger.backend.controller;

import com.evcharger.backend.dto.ChargerDTO;
import com.evcharger.backend.dto.CreateReservationRequestDTO;
import com.evcharger.backend.dto.ReservationResponseDTO;
import com.evcharger.backend.entity.Charger;
import com.evcharger.backend.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ReservationController {
    private static final String USER_HEADER = "X-User-Id";
    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponseDTO create(@RequestHeader(USER_HEADER) String userId,
                                         @Valid @RequestBody CreateReservationRequestDTO request) {
        return reservationService.createReservation(
                request.getChargerId(), userId, request.getStartTime(), request.getDurationHours());
    }

    @GetMapping("/reservations")
    public List<ReservationResponseDTO> getUserReservations(@RequestHeader(USER_HEADER) String userId) {
        return reservationService.getUserReservations(userId);
    }

    @GetMapping("/reservations/active")
    public List<ReservationResponseDTO> active() {
        return reservationService.getActiveReservations();
    }

    @DeleteMapping("/reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id, @RequestHeader(USER_HEADER) String userId) {
        reservationService.cancelReservation(id, userId);
    }

    @GetMapping("/chargers")
    public List<ChargerDTO> getChargers() {
        return reservationService.getAllChargers();
    }
}