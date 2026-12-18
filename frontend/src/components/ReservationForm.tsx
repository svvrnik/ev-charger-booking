import { useEffect, useState, type SubmitEvent } from 'react';
import { createReservation, fetchChargers } from '../api';
import type { Charger } from '../types';

const DURATION_OPTIONS = [1, 2, 3, 4, 5, 6];

const TIME_SLOTS: string[] = [];
for (let hour = 0; hour < 24; hour++) {
  const hh = String(hour).padStart(2, '0');
  TIME_SLOTS.push(`${hh}:00`, `${hh}:30`);
}

function getNextHalfHour(): { date: string; time: string } {
  const d = new Date();
  d.setSeconds(0, 0);
  if (d.getMinutes() < 30) {
    d.setMinutes(30);
  } else {
    d.setMinutes(0);
    d.setHours(d.getHours() + 1);
  }
  const pad = (n: number) => String(n).padStart(2, '0');
  return {
    date: `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`,
    time: `${pad(d.getHours())}:${pad(d.getMinutes())}`,
  };
}

function buildIsoStartTime(dateStr: string, timeStr: string): string {
  const [year, month, day] = dateStr.split('-').map(Number);
  const [hour, minute] = timeStr.split(':').map(Number);
  return new Date(year, month - 1, day, hour, minute, 0, 0).toISOString();
}

interface ReservationFormProps {
  onCreated: () => void;
}

export function ReservationForm({ onCreated }: ReservationFormProps) {
  const [defaultStart] = useState(() => getNextHalfHour());

  const [chargers, setChargers] = useState<Charger[]>([]);
  const [loadingChargers, setLoadingChargers] = useState(true);
  const [chargerId, setChargerId] = useState<number | ''>('');
  const [date, setDate] = useState(defaultStart.date);
  const [time, setTime] = useState(defaultStart.time);
  const [durationHours, setDurationHours] = useState(2);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function loadChargers() {
      try {
        const data = await fetchChargers();
        if (!cancelled) {
          setChargers(data);
          if (data.length > 0) {
            setChargerId(data[0].id);
          }
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Nie udało się pobrać listy ładowarek.'
          );
        }
      } finally {
        if (!cancelled) {
          setLoadingChargers(false);
        }
      }
    }

    loadChargers();

    return () => {
      cancelled = true;
    };
  }, []);

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (chargerId === '') {
      return;
    }

    setSubmitting(true);
    setError(null);
    setSuccess(null);

    try {
      await createReservation({
        chargerId,
        startTime: buildIsoStartTime(date, time),
        durationHours,
      });
      setSuccess('Rezerwacja została utworzona.');
      onCreated();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : 'Nie udało się utworzyć rezerwacji.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="card-section">
      <div className="section-header">
        <h2>Zarezerwuj ładowarkę</h2>
        <p className="muted">
          Rezerwacje zaczynają się o pełnej godzinie lub w pół do (w Twoim lokalnym czasie) i trwają 1–6 h.
        </p>
      </div>

      {loadingChargers ? (
        <p className="info-box">Ładowanie dostępnych ładowarek...</p>
      ) : (
        <form className="reservation-form" onSubmit={handleSubmit}>
          <label className="field">
            <span>Ładowarka</span>
            <select
              value={chargerId}
              onChange={(e) => setChargerId(Number(e.target.value))}
              disabled={submitting || chargers.length === 0}
              required
            >
              {chargers.map((charger) => (
                <option key={charger.id} value={charger.id}>
                  {charger.name} — {charger.location}
                </option>
              ))}
            </select>
          </label>

          <label className="field">
            <span>Data</span>
            <input
              type="date"
              value={date}
              min={defaultStart.date}
              onChange={(e) => setDate(e.target.value)}
              disabled={submitting}
              required
            />
          </label>

          <label className="field">
            <span>Godzina startu</span>
            <select
              value={time}
              onChange={(e) => setTime(e.target.value)}
              disabled={submitting}
            >
              {TIME_SLOTS.map((slot) => (
                <option key={slot} value={slot}>
                  {slot}
                </option>
              ))}
            </select>
          </label>

          <label className="field">
            <span>Czas trwania</span>
            <select
              value={durationHours}
              onChange={(e) => setDurationHours(Number(e.target.value))}
              disabled={submitting}
            >
              {DURATION_OPTIONS.map((option) => (
                <option key={option} value={option}>
                  {option} {option === 1 ? 'godzina' : option < 5 ? 'godziny' : 'godzin'}
                </option>
              ))}
            </select>
          </label>

          <button
            type="submit"
            className="btn-primary"
            disabled={submitting || chargerId === ''}
          >
            {submitting ? 'Rezerwuję...' : 'Zarezerwuj'}
          </button>
        </form>
      )}

      {error && (
        <div className="error-box" role="alert">
          {error}
        </div>
      )}

      {success && (
        <div className="success-box" role="status">
          {success}
        </div>
      )}
    </section>
  );
}