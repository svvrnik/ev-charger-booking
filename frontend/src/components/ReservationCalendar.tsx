import { useEffect, useState } from 'react';
import FullCalendar from '@fullcalendar/react';
import timeGridPlugin from '@fullcalendar/timegrid';
import plLocale from '@fullcalendar/core/locales/pl';
import {
  fetchActiveReservations,
  fetchChargers,
  fetchUserReservations,
} from '../api';
import type { Charger, Reservation } from '../types';

interface ReservationCalendarProps {
  refreshKey: number;
}

export function ReservationCalendar({ refreshKey }: ReservationCalendarProps) {
  const [reservations, setReservations] = useState<Reservation[]>([]);
  const [mineIds, setMineIds] = useState<Set<number>>(new Set());
  const [chargers, setChargers] = useState<Charger[]>([]);
  const [chargerId, setChargerId] = useState<number | 'all'>('all');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    Promise.all([
      fetchActiveReservations(),
      fetchUserReservations(),
      fetchChargers(),
    ])
      .then(([active, mine, chargerList]) => {
        if (!cancelled) {
          setReservations(active);
          setMineIds(new Set(mine.map((r) => r.id)));
          setChargers(chargerList);
          setError(null);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(
            err instanceof Error
              ? err.message
              : 'Nie udało się pobrać rezerwacji.'
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [refreshKey]);

  const events = reservations
    .filter((r) => chargerId === 'all' || r.chargerId === chargerId)
    .map((r) => {
      const isMine = mineIds.has(r.id);
      return {
        id: String(r.id),
        title: isMine ? `${r.chargerName} (Twoja)` : r.chargerName,
        start: r.startTime,
        end: r.endTime,
        backgroundColor: isMine ? '#16a34a' : '#94a3b8',
        borderColor: isMine ? '#15803d' : '#64748b',
      };
    });

  return (
    <section className="card-section">
      <div className="section-header">
        <h2>Kalendarz rezerwacji</h2>
        <p className="muted">
          Zielone: Twoje rezerwacje. Szare: zajęte przez innych.
        </p>
      </div>

      <div className="calendar-filter">
        <label className="field">
          <span>Ładowarka</span>
          <select
            value={chargerId}
            onChange={(e) =>
              setChargerId(
                e.target.value === 'all' ? 'all' : Number(e.target.value)
              )
            }
          >
            <option value="all">Wszystkie</option>
            {chargers.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </label>
      </div>

      {error && (
        <div className="error-box" role="alert" style={{ marginBottom: '1rem' }}>
          {error}
        </div>
      )}

      {loading ? (
        <p className="info-box">Ładowanie kalendarza...</p>
      ) : (
        <FullCalendar
          plugins={[timeGridPlugin]}
          initialView="timeGridWeek"
          locale={plLocale}
          firstDay={1}
          headerToolbar={{
            left: 'prev,next today',
            center: 'title',
            right: 'timeGridWeek,timeGridDay',
          }}
          allDaySlot={false}
          nowIndicator
          slotDuration="00:30:00"
          scrollTime="08:00:00"
          height={600}
          events={events}
        />
      )}
    </section>
  );
}