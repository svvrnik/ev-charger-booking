export type ReservationStatus = 'ACTIVE' | 'CANCELLED';

export interface DailyEnergyMix {
  date: string;
  cleanEnergyPercent: number | null;
  averageFuelMix: Record<string, number>;
  intervalCount: number;
  expectedIntervalCount: number;
}

export interface ChargingWindow {
  startTime: string;
  endTime: string;
  durationHours: number;
  cleanEnergyPercentage: number;
}

export interface Charger {
  id: number;
  name: string;
  location: string;
}

export interface CreateReservationRequest {
  chargerId: number;
  startTime: string;
  durationHours: number;
}

export interface Reservation {
  id: number;
  chargerId: number;
  chargerName: string;
  startTime: string;
  endTime: string;
  status: ReservationStatus;
}

export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
}