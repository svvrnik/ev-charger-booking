import { useState, type SubmitEvent} from 'react';
import { fetchChargingWindow } from '../api';
import type { ChargingWindow } from '../types';

const DURATION_OPTIONS = [1, 2, 3, 4, 5, 6];

function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('pl-PL', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso));
}

export function ChargingWindowSection() {
  const [hours, setHours] = useState(2);
  const [result, setResult] = useState<ChargingWindow | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoading(true);
    setError(null);

    try {
      const windowData = await fetchChargingWindow(hours);
      setResult(windowData);
    } catch (err) {
      setResult(null);
      setError(
        err instanceof Error
          ? err.message
          : 'Nie udało się znaleźć okna ładowania.'
      );
    } finally {
      setLoading(false);
    }
  }

  return (
    <section className="card-section">
      <div className="section-header">
        <h2>Najlepsze okno ładowania</h2>
        <p className="muted">
          Wybierz czas ładowania (1–6 h), aby znaleźć najczystszy ciągły przedział w najbliższych 48 godzinach.
        </p>
      </div>

      <form className="window-form" onSubmit={handleSubmit}>
        <label className="field">
          <span>Czas ładowania</span>
          <select
            value={hours}
            onChange={(e) => setHours(Number(e.target.value))}
            disabled={loading}
          >
            {DURATION_OPTIONS.map((option) => (
              <option key={option} value={option}>
                {option} {option === 1 ? 'godzina' : option < 5 ? 'godziny' : 'godzin'}
              </option>
            ))}
          </select>
        </label>

        <button type="submit" className="btn-primary" disabled={loading}>
          {loading ? 'Szukam...' : 'Znajdź najlepsze okno'}
        </button>
      </form>

      {error && (
        <div className="error-box" role="alert">
          {error}
        </div>
      )}

      {!error && result && (
        <div className="window-result">
          <div className="window-result-main">
            <div>
              <span className="muted">Od</span>
              <div className="window-time">{formatDateTime(result.startTime)}</div>
            </div>
            <span className="window-arrow">→</span>
            <div>
              <span className="muted">Do</span>
              <div className="window-time">{formatDateTime(result.endTime)}</div>
            </div>
          </div>

          <div className="window-result-stats">
            <span className="clean-percent">
              {result.cleanEnergyPercentage.toFixed(1)}%
            </span>
            <span className="muted">
              średnio czystej energii ({result.durationHours} h)
            </span>
          </div>
        </div>
      )}
    </section>
  );
}