import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ReservationForm } from './ReservationForm';
import { createReservation, fetchChargers } from '../api';

vi.mock('../api', () => ({
  fetchChargers: vi.fn(),
  createReservation: vi.fn(),
}));

const mockChargers = [
  { id: 1, name: 'Stacja Centrum', location: 'ul. Główna 1' },
  { id: 2, name: 'Stacja Północ', location: 'ul. Leśna 5' },
];

function futureDate(daysAhead = 2): string {
  const d = new Date();
  d.setDate(d.getDate() + daysAhead);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

describe('ReservationForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(fetchChargers).mockResolvedValue(mockChargers);
  });

  it('loads the list of chargers into the select dropdown', async () => {
    render(<ReservationForm onCreated={vi.fn()} />);

    expect(await screen.findByRole('option', { name: /Stacja Centrum/i })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /Stacja Północ/i })).toBeInTheDocument();
  });

  it('calls createReservation with chargerId, durationHours, and ISO startTime on submit', async () => {
    const user = userEvent.setup();
    const onCreated = vi.fn();
    vi.mocked(createReservation).mockResolvedValue({
      id: 10,
      chargerId: 2,
      chargerName: 'Stacja Północ',
      startTime: '2027-01-10T10:00:00Z',
      endTime: '2027-01-10T12:00:00Z',
      status: 'ACTIVE',
    });

    render(<ReservationForm onCreated={onCreated} />);

    const chargerSelect = await screen.findByLabelText(/ładowarka/i);
    await waitFor(() => expect(screen.getByRole('option', { name: /Stacja Północ/i })).toBeInTheDocument());
    await user.selectOptions(chargerSelect, '2');

    const dateInput = screen.getByLabelText(/data/i);
    await user.clear(dateInput);
    await user.type(dateInput, futureDate(2));

    const timeSelect = screen.getByLabelText(/godzina/i);
    await user.selectOptions(timeSelect, '10:00');

    const durationInput = screen.getByLabelText(/czas trwania/i);
    await user.selectOptions(durationInput, '2');

    await user.click(screen.getByRole('button', { name: /zarezerwuj/i }));

    await waitFor(() => {
      expect(createReservation).toHaveBeenCalledTimes(1);
    });

    const payload = vi.mocked(createReservation).mock.calls[0][0];
    expect(payload.chargerId).toBe(2);
    expect(payload.durationHours).toBe(2);
    expect(payload.startTime).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{3})?Z$/);
  });

  it('shows "Rezerwacja została utworzona" and calls onCreated on success', async () => {
    const user = userEvent.setup();
    const onCreated = vi.fn();
    vi.mocked(createReservation).mockResolvedValue({
      id: 11,
      chargerId: 1,
      chargerName: 'Stacja Centrum',
      startTime: '2027-01-10T10:00:00Z',
      endTime: '2027-01-10T11:00:00Z',
      status: 'ACTIVE',
    });

    render(<ReservationForm onCreated={onCreated} />);
    await screen.findByRole('option', { name: /Stacja Centrum/i });

    const dateInput = screen.getByLabelText(/data/i);
    await user.clear(dateInput);
    await user.type(dateInput, futureDate(2));
    await user.click(screen.getByRole('button', { name: /zarezerwuj/i }));

    expect(await screen.findByText(/Rezerwacja została utworzona/i)).toBeInTheDocument();
    expect(onCreated).toHaveBeenCalledTimes(1);
  });

  it('displays the 409 error message in role="alert" and does not call onCreated', async () => {
    const user = userEvent.setup();
    const onCreated = vi.fn();
    vi.mocked(createReservation).mockRejectedValue(
      new Error('This charger is already reserved in the selected time slot'),
    );

    render(<ReservationForm onCreated={onCreated} />);
    await screen.findByRole('option', { name: /Stacja Centrum/i });

    const dateInput = screen.getByLabelText(/data/i);
    await user.clear(dateInput);
    await user.type(dateInput, futureDate(2));
    await user.click(screen.getByRole('button', { name: /zarezerwuj/i }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('This charger is already reserved in the selected time slot');
    expect(onCreated).not.toHaveBeenCalled();
  });

  it('shows an error alert when fetching chargers fails', async () => {
    vi.mocked(fetchChargers).mockRejectedValueOnce(new Error('Nie udało się pobrać ładowarek'));

    render(<ReservationForm onCreated={vi.fn()} />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/Nie udało się pobrać ładowarek/i);
  });
});