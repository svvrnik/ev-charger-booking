import { useEffect, useState } from 'react';
import { EnergyMixSection } from './components/EnergyMixSection';
import { ChargingWindowSection } from './components/ChargingWindowSection';
import { ReservationForm } from './components/ReservationForm';
import { MyReservationsList } from './components/MyReservationsList';
import { ReservationCalendar } from './components/ReservationCalendar';

type Tab = 'energy' | 'reservations';
type Theme = 'light' | 'dark';

const THEME_STORAGE_KEY = 'ev_charger_theme';

const TABS: { id: Tab; label: string }[] = [
  { id: 'energy', label: 'Energia' },
  { id: 'reservations', label: 'Rezerwacje' },
];

const INTRO: Record<Tab, { eyebrow: string; title: string; text: string }> = {
  energy: {
    eyebrow: 'Prognoza miksu energetycznego',
    title: 'Ładuj, gdy sieć jest najczystsza',
    text: 'Sprawdź miks energetyczny na najbliższe dni i znajdź najlepsze okno do ładowania.',
  },
  reservations: {
    eyebrow: 'Stacje ładowania',
    title: 'Zaplanuj ładowanie',
    text: 'Wybierz stację i termin, zarządzaj rezerwacjami i sprawdź zajętość w kalendarzu.',
  },
};

function getInitialTheme(): Theme {
  try {
    const saved = localStorage.getItem(THEME_STORAGE_KEY);
    if (saved === 'light' || saved === 'dark') {
      return saved;
    }
  } catch {
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

export default function App() {
  const [refreshKey, setRefreshKey] = useState(0);
  const [activeTab, setActiveTab] = useState<Tab>('energy');
  const [theme, setTheme] = useState<Theme>(getInitialTheme);
  const intro = INTRO[activeTab];

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    try {
      localStorage.setItem(THEME_STORAGE_KEY, theme);
    } catch {
    }
  }, [theme]);

  function triggerRefresh() {
    setRefreshKey((prev) => prev + 1);
  }

  function toggleTheme() {
    setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'));
  }

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header-inner">
          <div className="brand">
            <span className="brand-mark" aria-hidden="true">
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2" />
              </svg>
            </span>
            <span className="brand-name">EV Charger Booking</span>
          </div>

          <div className="header-actions">
            <div className="tabs" role="tablist" aria-label="Widoki aplikacji">
              {TABS.map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  id={`tab-${tab.id}`}
                  aria-selected={activeTab === tab.id}
                  aria-controls={`panel-${tab.id}`}
                  className={`tab-btn ${activeTab === tab.id ? 'tab-btn--active' : ''}`}
                  onClick={() => setActiveTab(tab.id)}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            <button
              type="button"
              className="theme-toggle"
              onClick={toggleTheme}
              aria-label={
                theme === 'dark' ? 'Przełącz na jasny motyw' : 'Przełącz na ciemny motyw'
              }
              title={theme === 'dark' ? 'Jasny motyw' : 'Ciemny motyw'}
            >
              {theme === 'dark' ? (
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <circle cx="12" cy="12" r="4" />
                  <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41" />
                </svg>
              ) : (
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z" />
                </svg>
              )}
            </button>
          </div>
        </div>
      </header>

      <main className="app-main">
        <div className="page-intro">
          <span className="eyebrow">{intro.eyebrow}</span>
          <h1>{intro.title}</h1>
          <p className="muted">{intro.text}</p>
        </div>

        <div
          role="tabpanel"
          id="panel-energy"
          aria-labelledby="tab-energy"
          hidden={activeTab !== 'energy'}
        >
          <EnergyMixSection />
          <ChargingWindowSection />
        </div>

        {activeTab === 'reservations' && (
          <div role="tabpanel" id="panel-reservations" aria-labelledby="tab-reservations">
            <ReservationForm onCreated={triggerRefresh} />
            <MyReservationsList refreshKey={refreshKey} onCancelled={triggerRefresh} />
            <ReservationCalendar refreshKey={refreshKey} />
          </div>
        )}
      </main>

      <footer className="app-footer">
        Dane o miksie energetycznym: Carbon Intensity API (carbonintensity.org.uk)
      </footer>
    </div>
  );
}