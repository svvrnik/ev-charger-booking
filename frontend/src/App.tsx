import { EnergyMixSection } from './components/EnergyMixSection';
import { ChargingWindowSection } from './components/ChargingWindowSection';

export default function App() {
  return (
    <div className="app-container">
      <header className="app-header">
        <h1>EV Charger Booking</h1>
      </header>

      <main>
        <EnergyMixSection />
        <ChargingWindowSection />
      </main>
    </div>
  );
}