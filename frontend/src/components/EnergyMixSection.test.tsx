import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import { EnergyMixSection } from './EnergyMixSection';
import { fetchEnergyMix } from '../api';

vi.mock('../api', () => ({
  fetchEnergyMix: vi.fn(),
}));

describe('EnergyMixSection', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('marks "Najczystszy dzień" only on the card with the highest percentage', async () => {  vi.mocked(fetchEnergyMix).mockResolvedValue([
      { date: '2026-12-19', cleanEnergyPercent: 45.2, averageFuelMix: { wind: 30, gas: 54.8 } },
      { date: '2026-12-20', cleanEnergyPercent: 78.9, averageFuelMix: { wind: 60, solar: 18.9, gas: 21.1 } },
      { date: '2026-12-21', cleanEnergyPercent: 61.0, averageFuelMix: { nuclear: 40, wind: 21, gas: 39 } },
    ]);

    render(<EnergyMixSection />);

    const badges = await screen.findAllByText(/Najczystszy dzień/i);
    expect(badges).toHaveLength(1);

    const bestCard = badges[0].closest<HTMLElement>('.day-card-header')!.parentElement!;
    expect(within(bestCard).getByText(/78[.,]9\s*%/)).toBeInTheDocument();
  });

  it('shows "Brak danych" for days with null and does not mark them as cleanest', async () => {  vi.mocked(fetchEnergyMix).mockResolvedValue([
      { date: '2026-12-19', cleanEnergyPercent: 25.0, averageFuelMix: { wind: 25, gas: 75 } },
      { date: '2026-12-20', cleanEnergyPercent: null, averageFuelMix: {} },
      { date: '2026-12-21', cleanEnergyPercent: null, averageFuelMix: {} },
    ]);

    render(<EnergyMixSection />);

    const noDataLabels = await screen.findAllByText(/Brak danych/i);
    expect(noDataLabels).toHaveLength(2);

    const badges = screen.getAllByText(/Najczystszy dzień/i);
    expect(badges).toHaveLength(1);

    const bestCard = badges[0].closest<HTMLElement>('.day-card-header')!.parentElement!;
    expect(bestCard.querySelector('.clean-percent')).toHaveTextContent(/25[.,]0?\s*%/);
    expect(within(bestCard).queryByText(/Brak danych/i)).not.toBeInTheDocument();
  });

  it('displays an alert when the API request fails', async () => {  
    vi.mocked(fetchEnergyMix).mockRejectedValue(new Error('Błąd pobierania miksu'));

    render(<EnergyMixSection />);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/Błąd pobierania miksu/i);
  });
});