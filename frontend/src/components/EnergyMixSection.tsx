import { useEffect, useState } from 'react';
import { fetchEnergyMix } from '../api';
import type { DailyEnergyMix } from '../types';

const CLEAN_FUELS = new Set(['biomass', 'nuclear', 'hydro', 'wind', 'solar']);

const FUEL_LABELS: Record<string, string> = {
  biomass: 'Biomasa',
  nuclear: 'Atom',
  hydro: 'Woda',
  wind: 'Wiatr',
  solar: 'Słońce',
  gas: 'Gaz',
  coal: 'Węgiel',
  imports: 'Import',
  other: 'Inne',
};

function formatDayLabel(dateStr: string): string {
  const date = new Date(`${dateStr}T12:00:00Z`);
  return new Intl.DateTimeFormat('pl-PL', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    timeZone: 'UTC',
  }).format(date);
}

function findCleanestDate(days: DailyEnergyMix[]): string | null {
  let bestDate: string | null = null;
  let bestValue = -1;

  for (const day of days) {
    if (day.cleanEnergyPercent !== null && day.cleanEnergyPercent > bestValue) {
      bestValue = day.cleanEnergyPercent;
      bestDate = day.date;
    }
  }
  return bestDate;
}

export function EnergyMixSection() {
  const [days, setDays] = useState<DailyEnergyMix[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        const data = await fetchEnergyMix();
        if (!cancelled) {
          setDays(data);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Nie udało się pobrać miksu energetycznego.'
          );
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, []);

  const cleanestDate = findCleanestDate(days);

  return (
    <section className="card-section">
      <div className="section-header">
        <h2>Miks energetyczny (najbliższe 3 dni)</h2>
        <p className="muted">
          Zielone paski oznaczają czyste źródła energii (biomasa, atom, woda, wiatr, słońce).
        </p>
      </div>

      {loading && (
        <p className="info-box">Ładowanie danych o miksie energetycznym...</p>
      )}

      {!loading && error && (
        <div className="error-box" role="alert">
          Nie udało się pobrać danych: {error}
        </div>
      )}

      {!loading && !error && (
        <div className="mix-grid">
          {days.map((day) => {
            const isCleanest = day.date === cleanestDate;
            const sortedFuels = Object.entries(day.averageFuelMix).sort(
              (a, b) => b[1] - a[1]
            );

            return (
              <article
                key={day.date}
                className={`day-card ${isCleanest ? 'day-card--cleanest' : ''}`}
              >
                <div className="day-card-header">
                  <h3>{formatDayLabel(day.date)}</h3>
                  {isCleanest && (
                    <span className="badge-clean">Najczystszy dzień</span>
                  )}
                </div>

                {day.cleanEnergyPercent === null ? (
                  <p className="muted">Brak danych z API dla tego dnia.</p>
                ) : (
                  <>
                    <div className="clean-summary">
                      <span className="clean-percent">
                        {day.cleanEnergyPercent.toFixed(1)}%
                      </span>
                      <span className="muted">czystej energii</span>
                    </div>

                    <p className="data-completeness">
                      {day.intervalCount >= day.expectedIntervalCount
                        ? `Pełna doba (${day.intervalCount}/${day.expectedIntervalCount})`
                        : `Dane częściowe: ${day.intervalCount}/${day.expectedIntervalCount} przedziałów`}
                    </p>

                    <div className="fuel-list">
                      {sortedFuels.map(([fuel, perc]) => {
                        const isClean = CLEAN_FUELS.has(fuel);
                        return (
                          <div key={fuel} className="fuel-row">
                            <span className="fuel-name">
                              {FUEL_LABELS[fuel] ?? fuel}
                            </span>
                            <div className="fuel-bar-track">
                              <div
                                className={`fuel-bar-fill ${
                                  isClean
                                    ? 'fuel-bar-fill--clean'
                                    : 'fuel-bar-fill--other'
                                }`}
                                style={{
                                  width: `${Math.min(100, Math.max(0, perc))}%`,
                                }}
                              />
                            </div>
                            <span className="fuel-perc">
                              {perc.toFixed(1)}%
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  </>
                )}
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}