import { useEffect, useState } from 'react';
import { cancelReservation, fetchUserReservations } from '../api';
import type { Reservation } from '../types';

function formatRange(startIso: string, endIso: string): string {
  const start = new Date(startIso);
  const end = new Date(endIso);

  const datePart = new Intl.DateTimeFormat('pl-PL', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  }).format(start);

  const timeFmt = new Intl.DateTimeFormat('pl-PL', {
    hour: '2-digit',
    minute: '2-digit',
  });

  return `${datePart}, ${timeFmt.format(start)}–${timeFmt.format(end)}`;
}

function formatIcsDate(iso: string): string {
  return new Date(iso).toISOString().replace(/[-:]/g, '').replace(/\.\d{3}Z$/, 'Z');
}

function escapeIcsText(value: string): string {
  return value
    .replace(/\\/g, '\\\\')
    .replace(/;/g, '\\;')
    .replace(/,/g, '\\,')
    .replace(/\r?\n/g, '\\n');
}

function downloadReservationIcs(res: Reservation): void {
  const lines = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//EV Charger Booking//PL',
    'CALSCALE:GREGORIAN',
    'BEGIN:VEVENT',
    `UID:ev-reservation-${res.id}@ev-charger-booking`,
    `DTSTAMP:${formatIcsDate(new Date().toISOString())}`,
    `DTSTART:${formatIcsDate(res.startTime)}`,
    `DTEND:${formatIcsDate(res.endTime)}`,
    `SUMMARY:${escapeIcsText(`Ładowanie EV - ${res.chargerName}`)}`,
    `DESCRIPTION:${escapeIcsText(`Rezerwacja ładowarki ${res.chargerName} (#${res.id})`)}`,
    'END:VEVENT',
    'END:VCALENDAR',
  ];

  const blob = new Blob([`${lines.join('\r\n')}\r\n`], {
    type: 'text/calendar;charset=utf-8',
  });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `ev-reservation-${res.id}.ics`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

interface MyReservationsListProps {
  refreshKey: number;
  onCancelled: () => void;
}

export function MyReservationsList({
  refreshKey,
  onCancelled,
}: MyReservationsListProps) {
  const [reservations, setReservations] = useState<Reservation[]>([]);
  const [loading, setLoading] = useState(true);
  const [cancellingId, setCancellingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        const data = await fetchUserReservations();
        if (!cancelled) {
          setReservations(data);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Nie udało się pobrać Twoich rezerwacji.'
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
  }, [refreshKey]);

  async function handleCancel(id: number) {
    setCancellingId(id);
    setError(null);

    try {
      await cancelReservation(id);
      onCancelled();
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : 'Nie udało się anulować rezerwacji.'
      );
    } finally {
      setCancellingId(null);
    }
  }

  return (
    <section className="card-section">
      <div className="section-header">
        <h2>Moje rezerwacje</h2>
        <p className="muted">
          Rezerwacje przypisane do tej przeglądarki (identyfikator w nagłówku X-User-Id).
        </p>
      </div>

      {error && (
        <div className="error-box" role="alert" style={{ marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      {loading ? (
        <p className="info-box">Ładowanie rezerwacji...</p>
      ) : reservations.length === 0 ? (
        <p className="muted">Nie masz jeszcze żadnych rezerwacji.</p>
      ) : (
        <ul className="reservation-list">
          {reservations.map((res) => {
            const isCancelled = res.status === 'CANCELLED';
            const isBusy = cancellingId === res.id;

            return (
              <li
                key={res.id}
                className={`reservation-item ${
                  isCancelled ? 'reservation-item--cancelled' : ''
                }`}
              >
                <div className="reservation-info">
                  <strong>{res.chargerName}</strong>
                  <span className="muted">
                    {formatRange(res.startTime, res.endTime)}
                  </span>
                </div>

                <div className="reservation-actions">
                  <span
                    className={
                      isCancelled ? 'badge-cancelled' : 'badge-clean'
                    }
                  >
                    {isCancelled ? 'Anulowana' : 'Aktywna'}
                  </span>

                  {!isCancelled && (
                    <>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => downloadReservationIcs(res)}
                        title="Pobierz plik .ics do Google lub Apple Calendar"
                      >
                        Do kalendarza
                      </button>

                      <button
                        type="button"
                        className="btn-danger"
                        onClick={() => handleCancel(res.id)}
                        disabled={isBusy}
                      >
                        {isBusy ? 'Anulowanie...' : 'Anuluj'}
                      </button>
                    </>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}