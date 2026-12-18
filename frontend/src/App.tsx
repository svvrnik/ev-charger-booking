import { useState } from 'react';
import { EnergyMixSection } from './components/EnergyMixSection';
import { ChargingWindowSection } from './components/ChargingWindowSection';
import { ReservationForm } from './components/ReservationForm';
import { MyReservationsList } from './components/MyReservationsList';
import { ReservationCalendar } from './components/ReservationCalendar';

export default function App() {
  const [refreshKey, setRefreshKey] = useState(0);

  function triggerRefresh() {
    setRefreshKey((prev) => prev + 1);
  }

  return (
    <div className="app-container">
      <header className="app-header">
        <h1>EV Charger Booking</h1>
      </header>

      <main>
        <EnergyMixSection />
        <ChargingWindowSection />
        <ReservationForm onCreated={triggerRefresh} />
        <MyReservationsList refreshKey={refreshKey} onCancelled={triggerRefresh} />
        <ReservationCalendar refreshKey={refreshKey} />
      </main>
    </div>
  );
}