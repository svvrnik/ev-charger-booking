import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ReservationCalendar } from './ReservationCalendar';
import {
  fetchActiveReservations,
  fetchChargers,
  fetchUserReservations,
} from '../api';
import type { Charger, Reservation } from '../types';

type MockCalendarEvent = {
  id?: string | number;
  title?: string;
  backgroundColor?: string;
  borderColor?: string;
  color?: string;
};

vi.mock('@fullcalendar/react', () => ({
  default: ({ events = [] }: { events?: MockCalendarEvent[] }) => (
    <div data-testid="mock-calendar">
      {events.map((ev, idx) => (
        <div
          key={ev.id ?? idx}
          data-testid="calendar-event"
          data-color={ev.backgroundColor ?? ev.color ?? ev.borderColor ?? ''}
        >
          {ev.title}
        </div>
      ))}
    </div>
  ),
}));

vi.mock('@fullcalendar/timegrid', () => ({ default: {} }));
vi.mock('@fullcalendar/daygrid', () => ({ default: {} }));
vi.mock('@fullcalendar/interaction', () => ({ default: {} }));

vi.mock('../api', () => ({
  fetchActiveReservations: vi.fn(),
  fetchUserReservations: vi.fn(),
  fetchChargers: vi.fn(),
}));

const chargers: Charger[] = [
  { id: 1, name: 'Stacja Centrum', location: 'Centrum' },
  { id: 2, name: 'Stacja Północ', location: 'Północ' },
];

const activeReservations: Reservation[] = [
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
    startTime: '2027-01-10T14:00:00Z',
    endTime: '2027-01-10T16:00:00Z',
    status: 'ACTIVE',
  },
];

describe('ReservationCalendar', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(fetchActiveReservations).mockResolvedValue(activeReservations);
    vi.mocked(fetchUserReservations).mockResolvedValue([activeReservations[0]]);
    vi.mocked(fetchChargers).mockResolvedValue(chargers);
  });

  it('marks own events with "(Twoja)" and gives them a different color than others', async () => {
    render(<ReservationCalendar refreshKey={0} />);

    const events = await screen.findAllByTestId('calendar-event');
    expect(events).toHaveLength(2);

    const mine = events.find((el) => el.textContent?.includes('(Twoja)'));
    const other = events.find((el) => !el.textContent?.includes('(Twoja)'));

    if (!mine || !other) {
      throw new Error('Expected one "(Twoja)" event and one other event');
    }

    expect(mine.getAttribute('data-color')).not.toBe('');
    expect(mine.getAttribute('data-color')).not.toBe(other.getAttribute('data-color'));
  });

  it('filters calendar events by selected charger', async () => {
    const user = userEvent.setup();
    render(<ReservationCalendar refreshKey={0} />);

    const calendar = await screen.findByTestId('mock-calendar');
    expect(within(calendar).getAllByTestId('calendar-event')).toHaveLength(2);

    const filter = screen.getByRole('combobox');
    await user.selectOptions(filter, '1');

    const filtered = within(calendar).getAllByTestId('calendar-event');
    expect(filtered).toHaveLength(1);
    expect(filtered[0]).toHaveTextContent(/Stacja Centrum/i);
  });
});