# EventSphere AI

Smart Event & Crowd Management System built with **Java 21+**, **Spring Boot 3.4**, **MongoDB**, **Google GenAI (`gemini-3.8-flash`)**, and a clean interactive web UI.

## Modules (6 Clean Modules)

1. **Auth & Role Module** (`User`, `AuthService`, `AuthController`, `SecurityConfig`): Signup & Login with BCrypt hashing for `USER` (Attendee) and `ADMIN` (Local Event Organizer).
2. **Event & Live Crowd Control Module** (`Event`, `SeatTier`, `EventService`, `EventController`, `DataSeeder`): Create/edit/delete events, auto-add popular city events, external booking link fallback, and **Live + % Crowd controls** so organizers can update live status and crowd % on their own events.
3. **Crowd & Seat Analysis Module** (`EventAnalysis`, `AnalysisService`, `AnalysisController`): Normal crowd density prediction, event popularity forecasting, and seat suggestions using Gemini AI with a deterministic statistical fallback.
4. **Ticket Booking Module** (`Booking`, `BookingService`, `BookingController`): Direct seat-tier booking, seat assignment, and cancellation.
5. **MongoDB Repository Layer** (`UserRepository`, `EventRepository`, `BookingRepository`).
6. **Frontend Web UI** (`index.html`, `styles.css`, `app.js`): Interactive event discovery, booking, crowd analysis modal, and Organizer Studio.

## Running the Project

```bash
cd eventsphere-ai
mvn spring-boot:run
```

Then open **http://localhost:8080**.

### Demo Accounts
- **Attendee (`USER`)**: `user@eventsphere.in` / `user123`
- **Event Organizer (`ADMIN`)**: `organizer@eventsphere.in` / `admin123`

## Core REST Endpoints
- `POST /api/auth/signup` · `POST /api/auth/login` · `POST /api/auth/logout` · `GET /api/auth/me`
- `GET /api/events` · `GET /api/events/{id}` · `GET /api/events/mine` (`ADMIN`)
- `POST /api/events` (`ADMIN`) · `PUT /api/events/{id}` (`ADMIN`) · `PUT /api/events/{id}/crowd` (`ADMIN`) · `POST /api/events/sync-popular` (`ADMIN`) · `DELETE /api/events/{id}` (`ADMIN`)
- `GET /api/events/{id}/analysis` · `POST /api/events/{id}/analyze`
- `POST /api/bookings` · `GET /api/bookings/my` · `POST /api/bookings/{id}/cancel`
