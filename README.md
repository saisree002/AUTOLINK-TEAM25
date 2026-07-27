# AutoLink - Rural Shared Mobility Network

Full-stack project: **React.js + Spring Boot + MySQL**

## Folder Structure
```
autolink/
├── backend/          Spring Boot REST API (Java)
├── frontend/          React.js app (Vite)
└── database/           schema.sql (reference - Spring Boot auto-creates tables)
```

---

## 1. Backend Setup (Spring Boot)

### Requirements
- Java 17+
- Maven (or use IntelliJ/VS Code which bundles it)
- MySQL Server running locally

### Steps
1. Open MySQL and make sure it's running. You don't need to manually create the database -
   it will auto-create (`createDatabaseIfNotExist=true`).
2. Open `backend/src/main/resources/application.properties` and set your MySQL password:
   ```
   spring.datasource.username=root
   spring.datasource.password=YOUR_MYSQL_PASSWORD
   ```
3. Open the `backend` folder in VS Code / IntelliJ.
4. Run:
   ```bash
   cd backend
   # Option A (recommended for quick local dev - uses in-memory H2):
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

   # Option B (use MySQL):
   # Ensure `spring.datasource.username` and `spring.datasource.password` are set in `backend/src/main/resources/application.properties`
   mvn spring-boot:run
   ```
   Or just run `AutolinkApplication.java` directly from your IDE.
5. Backend starts at: **http://localhost:8080**

Tables (`users`, `drivers`, `waiting_requests`, `trips`) are auto-created on first run via
`spring.jpa.hibernate.ddl-auto=update`.

### Notes on dev profile
- `application-dev.properties` uses an embedded H2 database and enables the H2 console at `/h2-console`.
- Use the `dev` profile for local development when you don't want to set up MySQL.

---

## 2. Frontend Setup (React + Vite)

### Requirements
- Node.js 18+

### Steps
```bash
cd frontend
npm install
npm run dev
```
Frontend starts at: **http://localhost:5173**

---

## 3. How to Use / Demo Flow

1. Open `http://localhost:5173` → Login page.
2. **Driver flow**: Choose "Driver" → enter name, phone, vehicle number → Login →
   Press **Start Route** (allow browser location permission) → seats show as available.
3. **Passenger flow** (open in another browser tab/incognito): Choose "Passenger" →
   enter name, phone → Login → enter pickup landmark, destination, passenger count →
   press **I'm Waiting Here**.
4. Passenger tab will show the driver in **Nearby Autos** within ~5 seconds (auto-polling).
5. Passenger presses **Boarded** → seat count reduces on driver's side automatically.
6. **Admin flow**: On login page click "Admin ga login avvali?" → Enter Admin Dashboard →
   view live stats, all drivers, all passengers.

---

## 4. API Endpoints Reference

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/passenger/login` | Passenger login/register |
| POST | `/api/auth/driver/login` | Driver login/register |
| POST | `/api/passenger/waiting-request` | Create a waiting request |
| GET | `/api/passenger/nearby-autos?lat&lng` | Get nearby active autos |
| POST | `/api/passenger/waiting-request/{id}/board` | Confirm boarding |
| GET | `/api/passenger/history/{userId}` | Passenger's past requests |
| POST | `/api/driver/{id}/start-route` | Start route |
| POST | `/api/driver/{id}/end-route` | End route |
| PUT | `/api/driver/{id}/location` | Update live GPS location |
| PUT | `/api/driver/{id}/seats` | Update available seats |
| GET | `/api/driver/{id}/waiting-passengers` | View nearby waiting passengers |
| GET | `/api/admin/drivers` | List all drivers |
| GET | `/api/admin/users` | List all passengers |
| GET | `/api/admin/reports` | Dashboard summary stats |
| DELETE | `/api/admin/drivers/{id}` | Remove a driver |
| DELETE | `/api/admin/users/{id}` | Remove a passenger |

---

## 5. Notes / Next Steps (Future Scope)

- **Real-time**: Currently uses polling (every 5-7 sec) instead of WebSockets - works fine for
  a demo, but for production add Spring WebSocket / STOMP for instant push updates.
- **OTP verification**: Login is currently phone-based without real OTP SMS. Add Twilio/MSG91
  integration for production.
- **Google Maps**: Nearby-auto distance uses Haversine formula (straight-line distance). Swap in
  Google Maps Directions API for real road-distance ETA.
- **SOS button**: Currently a demo alert. Wire it to notify emergency contacts / admin panel.
- Deployment: Backend → Render/Railway, Frontend → Vercel/Netlify, DB → Railway MySQL/PlanetScale.
