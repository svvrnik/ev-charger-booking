# EV Charger Booking

A web application for electric car users. It helps users check the energy mix in Great Britain, find a good time to charge a car and manage charger reservations.

## Features

### Energy mix

- Shows the average energy mix for today, tomorrow and the next day.
- Shows the share of each energy source.
- Calculates the clean energy share from biomass, nuclear, hydro, wind and solar.
- Marks the day with the highest clean energy share.
- Shows a clear message when no data is available for a day.

### Best charging time

- The user can choose a charging time from 1 to 6 hours.
- The backend checks the next 48 hours, starting at the next half-hour boundary.
- The calculation uses half-hour intervals. For example, a 3-hour window needs 6 intervals.
- The selected window must contain continuous intervals. It can start on one day and end on the next day.
- The result includes the start time, end time and average clean energy share.

### Charger reservations

- The application has three example chargers stored in the database.
- The user can choose a charger, date, start time and duration.
- A reservation cannot start in the past and must last from 1 to 6 full hours.
- Start times are limited to the full hour or half past the hour.
- Active reservations for the same charger cannot overlap.
- Different chargers can be reserved at the same time.
- Reservations are saved in PostgreSQL. Cancelling a reservation changes its status to `CANCELLED`.
- Users can see their reservations and cancel them.
- The calendar shows active reservations and allows the user to filter them by charger.

## Technology

### Backend

- Java 21
- Spring Boot
- Spring Data JPA
- PostgreSQL
- Flyway
- Maven
- Testcontainers and JUnit for tests

### Frontend

- React
- TypeScript
- Vite
- FullCalendar
- Vitest and React Testing Library

## Project structure

```text
ev-charger-booking/
├── backend/   Spring Boot application
└── frontend/  React and TypeScript application
```

The frontend and backend are separate applications. They communicate through a REST API.

## Energy data

The application uses the [Carbon Intensity API](https://carbon-intensity.github.io/api-definitions/) for Great Britain.

The API provides generation mix data in 30-minute intervals. The backend uses the `Europe/London` time zone to calculate the three calendar days. API timestamps are handled as UTC instants.

The clean energy share is the sum of these sources:

- Biomass
- Nuclear
- Hydro
- Wind
- Solar

For the best charging time, the backend checks windows with `hours * 2` half-hour intervals. It ignores windows with gaps between intervals.

The app requests generation mix data with the `/generation/{from}/{to}` endpoint. The official API documentation describes this endpoint as a way to get generation mix between two timestamps. It does not clearly state that this endpoint provides forecasted generation mix for future timestamps. Future data availability should therefore be checked against the live API.

When the API returns no intervals for a day, the backend returns `cleanEnergyPercent: null` and an empty `averageFuelMix` map. The frontend displays a no-data message instead of showing `0%`. If the external API returns an error, the backend responds with HTTP 503. The charging-window endpoint also responds with HTTP 503 when there is not enough continuous data for the selected duration.

## Database

PostgreSQL is used to store chargers and reservations. The deployed database is hosted on Neon. Flyway applies the database migrations when the backend starts.

The migrations:

1. Create the `chargers` and `reservations` tables.
2. Add three example chargers.
3. Add a database constraint that prevents overlapping active reservations for the same charger.

The last migration uses the PostgreSQL `btree_gist` extension. The database must support this extension.

## Running the project locally

### Requirements

- Java 21
- Node.js and npm
- PostgreSQL
- Docker is needed to run the repository tests that use Testcontainers.

### 1. Prepare the database

Create a PostgreSQL database, for example `ev_charger_booking`.

Create a file named `.env` in the `backend` directory and add your database connection string:

```env
DB_URL=jdbc:postgresql://localhost:5432/ev_charger_booking?user=postgres&password=your_password
```

Use your own database name, user and password. Do not commit this file to Git.

### 2. Run the backend

Open a terminal and run:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, use:

```cmd
mvnw.cmd spring-boot:run
```

The backend starts on `http://localhost:8080`. Flyway runs the database migrations during startup.

The default CORS origin is `http://localhost:5173`. To use another frontend address, set the `CORS_ALLOWED_ORIGINS` environment variable in the backend environment.

### 3. Run the frontend

Create a file named `.env` in the `frontend` directory:

```env
VITE_API_URL=http://localhost:8080
```

Then run:

```bash
cd frontend
npm ci
npm run dev
```

The frontend is available at `http://localhost:5173`.

## REST API

| Method | Endpoint | Description |
| --- | --- | --- |
| GET | `/api/health` | Checks if the backend is running. |
| GET | `/api/energy-mix` | Returns the energy mix for three days. |
| GET | `/api/charging-window?hours=3` | Finds the best charging window for 1 to 6 hours. |
| GET | `/api/chargers` | Returns all chargers. |
| POST | `/api/reservations` | Creates a reservation. |
| GET | `/api/reservations` | Returns reservations for the user. |
| GET | `/api/reservations/active` | Returns all active reservations for the calendar. |
| DELETE | `/api/reservations/{id}` | Cancels a reservation owned by the user. |

The reservation endpoints that work with a user's reservations require the `X-User-Id` request header.

Example request body for `POST /api/reservations`:

```json
{
  "chargerId": 1,
  "startTime": "2027-01-15T10:00:00Z",
  "durationHours": 2
}
```

## User identification

This version does not have user registration or login. The frontend creates a random UUID for each browser profile and saves it in `localStorage`. It sends this value in the `X-User-Id` header. This lets the application show reservations created in the same browser profile.

This is a simple solution for a demo. It is not a full authentication system and should not be used as the only security measure in a production application.

## Tests

### Backend

Run the backend tests from the `backend` directory:

```bash
./mvnw test
```

The backend tests cover:

- Energy mix calculations and clean energy share.
- Charging window calculations, including windows across midnight and missing intervals.
- Reservation validation, ownership and cancellation.
- REST controllers and error responses.
- Database rules for overlapping reservations.
- URL creation, timestamp parsing and error handling in the Carbon Intensity API client. The API responses are mocked in these tests.

The repository tests use Testcontainers with PostgreSQL. Docker is needed to run them. These tests are skipped when Docker is not available.

### Frontend

Run the frontend tests from the `frontend` directory:

```bash
npm test
```

The frontend tests check API requests, displayed data, form actions, reservation list behaviour and error messages.

You can also run the build and linter:

```bash
npm run build
npm run lint
```

## Main design decisions

- The frontend and backend are separate applications.
- The backend uses controllers for HTTP requests and services for business logic.
- The Carbon Intensity API is called from a separate client class. This keeps external API communication outside the calculation logic.
- `Instant` is used for reservation and API timestamps. The `Europe/London` time zone is used when the backend calculates calendar days in Great Britain.
- Energy calculations use half-hour intervals because this is the time range returned by the API.
- PostgreSQL stores reservations so that they remain available after the application is restarted.
- Reservation overlap is checked in the service and also protected by a database constraint. This helps prevent conflicts when two requests arrive at almost the same time.
- The database uses a half-open time range, so reservations from 10:00 to 11:00 and from 11:00 to 12:00 are allowed one after the other.
- A cancelled reservation stays in the database with the `CANCELLED` status. It does not block the charger for a new reservation.

## Deployment

The backend includes a Dockerfile and can be deployed as a container. The database connection is set with the `DB_URL` environment variable. The allowed frontend address is set with `CORS_ALLOWED_ORIGINS`. The frontend uses `VITE_API_URL` to find the backend.

>Note: Backend runs on the Render Free plan, it spins down after few minutes without incoming traffic. The first request after that may take about one minute while the service starts.

- Frontend: [https://ev-charger-booking-pearl.vercel.app](https://ev-charger-booking-pearl.vercel.app)
- Backend health check: [https://ev-charger-api.onrender.com/api/health](https://ev-charger-api.onrender.com/api/health)