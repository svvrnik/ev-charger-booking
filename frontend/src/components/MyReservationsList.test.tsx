import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MyReservationsList } from './MyReservationsList';
import { cancelReservation, fetchUserReservations } from '../api';
import type { Reservation } from '../types';

vi.mock('../api', () => ({
  fetchUserReservations: vi.fn(),
  cancelReservation: vi.fn(),
}));

const sampleReservations: Reservation[] = [
  {
    id: 1,
    chargerId: 1,
    chargerName: 'Stacja Centrum',
    startTime: '2027-01-10T10:00:00Z',
    endTime: '2027-01-10T12:00:00Z',
    status: 'ACTIVE',
  },
  {
    id: 2,
    chargerId: 2,
    chargerName: 'Stacja Północ',
    startTime: '2027-01-11T14:00:00Z',
    endTime: '2027-01-11T15:00:00Z',
    status: 'CANCELLED',
  },
];

describe('MyReservationsList', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows the "Anuluj" button only for active reservations', async () => {
    vi.mocked(fetchUserReservations).mockResolvedValue(sampleReservations);

    render(<MyReservationsList refreshKey={0} onCancelled={vi.fn()} />);

    expect(await screen.findByText(/Stacja Centrum/i)).toBeInTheDocument();
    expect(screen.getByText(/Stacja Północ/i)).toBeInTheDocument();

    const cancelButtons = screen.getAllByRole('button', { name: /Anuluj/i });
    expect(cancelButtons).toHaveLength(1);
  });

  it('calls cancelReservation(id) and onCancelled when "Anuluj" is clicked', async () => {
   const user = userEvent.setup();
    const onCancelled = vi.fn();
    vi.mocked(fetchUserReservations).mockResolvedValue([sampleReservations[0]]);
    vi.mocked(cancelReservation).mockResolvedValue(undefined);

    render(<MyReservationsList refreshKey={0} onCancelled={onCancelled} />);

    const cancelButton = await screen.findByRole('button', { name: /Anuluj/i });
    await user.click(cancelButton);

    await waitFor(() => {
      expect(cancelReservation).toHaveBeenCalledWith(1);
      expect(onCancelled).toHaveBeenCalledTimes(1);
    });
  });

  it('displays "Nie masz jeszcze żadnych rezerwacji" when the list is empty', async () => {
   vi.mocked(fetchUserReservations).mockResolvedValue([]);

    render(<MyReservationsList refreshKey={0} onCancelled={vi.fn()} />);

    expect(await screen.findByText(/Nie masz jeszcze żadnych rezerwacji/i)).toBeInTheDocument();
  });

  it('shows an error alert when cancelling fails', async () => {
    const user = userEvent.setup();
    const onCancelled = vi.fn();
    vi.mocked(fetchUserReservations).mockResolvedValue([sampleReservations[0]]);
    vi.mocked(cancelReservation).mockRejectedValue(new Error('Nie można anulować rezerwacji'));

    render(<MyReservationsList refreshKey={0} onCancelled={onCancelled} />);

    const cancelButton = await screen.findByRole('button', { name: /Anuluj/i });
    await user.click(cancelButton);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/Nie można anulować rezerwacji/i);
    expect(onCancelled).not.toHaveBeenCalled();
  });
});