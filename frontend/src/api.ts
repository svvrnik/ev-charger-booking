import type {
  Charger,
  ChargingWindow,
  CreateReservationRequest,
  DailyEnergyMix,
  ProblemDetail,
  Reservation,
} from './types';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';
const USER_ID_STORAGE_KEY = 'ev_charger_user_id';
const USER_ID_HEADER = 'X-User-Id';

export function getUserId(): string {
  let userId = localStorage.getItem(USER_ID_STORAGE_KEY);
  if (!userId) {
    userId = crypto.randomUUID();
    localStorage.setItem(USER_ID_STORAGE_KEY, userId);
  }
  return userId;
}
async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, options);

  if (!response.ok) {
    let message = `Błąd serwera (${response.status})`;
    try {
      const problem: ProblemDetail | null = await response.json();
      if (problem?.detail) {
        message = problem.detail;
      } else if (problem?.title) {
        message = problem.title;
      }
    } catch {
    }
    throw new Error(message);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return response.json() as Promise<T>;
}

export function fetchEnergyMix(): Promise<DailyEnergyMix[]> {
  return request<DailyEnergyMix[]>('/api/energy-mix');
}

export function fetchChargingWindow(hours: number): Promise<ChargingWindow> {
  return request<ChargingWindow>(`/api/charging-window?hours=${hours}`);
}

export function fetchChargers(): Promise<Charger[]> {
  return request<Charger[]>('/api/chargers');
}

export function fetchUserReservations(): Promise<Reservation[]> {
  return request<Reservation[]>('/api/reservations', {
    headers: { [USER_ID_HEADER]: getUserId() },
  });
}

export function fetchActiveReservations(): Promise<Reservation[]> {
  return request<Reservation[]>('/api/reservations/active');
}

export function createReservation(payload: CreateReservationRequest): Promise<Reservation> {
  return request<Reservation>('/api/reservations', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      [USER_ID_HEADER]: getUserId(),
    },
    body: JSON.stringify(payload),
  });
}

export function cancelReservation(reservationId: number): Promise<void> {
  return request<void>(`/api/reservations/${reservationId}`, {
    method: 'DELETE',
    headers: { [USER_ID_HEADER]: getUserId() },
  });
}