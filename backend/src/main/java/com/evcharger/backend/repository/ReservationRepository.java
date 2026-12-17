package com.evcharger.backend.repository;

import com.evcharger.backend.entity.Reservation;
import com.evcharger.backend.entity.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    boolean existsByChargerIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThan(Long chargerId, ReservationStatus status, Instant newEnd, Instant newStart);

    List<Reservation> findByStatusOrderByStartTimeAsc(ReservationStatus status);

    List<Reservation> findByUserIdOrderByStartTimeAsc(String userId);
}
