import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ChargingWindowSection } from './ChargingWindowSection';
import { fetchChargingWindow } from '../api';

vi.mock('../api', () => ({
  fetchChargingWindow: vi.fn(),
}));

describe('ChargingWindowSection', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('calls fetchChargingWindow with the selected number of hours on submit', async () => {  const user = userEvent.setup();
    vi.mocked(fetchChargingWindow).mockResolvedValue({
      startTime: '2027-01-10T10:00:00Z',
      endTime: '2027-01-10T13:00:00Z',
      durationHours: 3,
      cleanEnergyPercentage: 74.56,
    });

    render(<ChargingWindowSection />);

    const hoursControl = screen.getByLabelText(/godzin|czas|długość/i);
    await user.selectOptions(hoursControl, '3');
    await user.click(screen.getByRole('button', { name: /znajdź|sprawdź|szukaj|oblicz/i }));

    await waitFor(() => {
      expect(fetchChargingWindow).toHaveBeenCalledWith(3);
    });
  });

  it('displays start time, end time, and clean energy percentage rounded to one decimal place', async () => {
    const user = userEvent.setup();
    const startTime = '2027-01-10T10:00:00Z';
    const endTime = '2027-01-10T12:00:00Z';

    vi.mocked(fetchChargingWindow).mockResolvedValue({
      startTime,
      endTime,
      durationHours: 2,
      cleanEnergyPercentage: 74.56,
    });

    render(<ChargingWindowSection />);
    await user.click(screen.getByRole('button', { name: /znajdź|sprawdź|szukaj|oblicz/i }));

    expect(await screen.findByText(/74[.,]6\s*%/)).toBeInTheDocument();

    const formatTime = (iso: string) =>
      new Intl.DateTimeFormat('pl-PL', { hour: '2-digit', minute: '2-digit' }).format(new Date(iso));

    expect(screen.getByText(new RegExp(formatTime(startTime)))).toBeInTheDocument();
    expect(screen.getByText(new RegExp(formatTime(endTime)))).toBeInTheDocument();
  });

  it('shows an error alert and hides the result when the API request fails', async () => {
    const user = userEvent.setup();
    vi.mocked(fetchChargingWindow).mockRejectedValue(new Error('Błąd serwera (503)'));

    render(<ChargingWindowSection />);
    await user.click(screen.getByRole('button', { name: /znajdź|sprawdź|szukaj|oblicz/i }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/Błąd serwera \(503\)/i);
    expect(screen.queryByText(/%/)).not.toBeInTheDocument();
  });
});