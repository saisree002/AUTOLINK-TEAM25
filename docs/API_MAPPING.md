# API Mapping — AutoLink

This document maps backend REST endpoints to controller classes and frontend callers.

| HTTP Method | Endpoint | Controller | Frontend Caller |
|---:|---|---|---|
| GET | /api/admin/drivers | `AdminController` | `AdminDashboard.jsx` |
| GET | /api/admin/users | `AdminController` | `AdminDashboard.jsx` |
| DELETE | /api/admin/drivers/{driverId} | `AdminController` | `AdminDashboard.jsx` |
| DELETE | /api/admin/users/{userId} | `AdminController` | `AdminDashboard.jsx` |
| GET | /api/admin/reports | `AdminController` | `AdminDashboard.jsx` |
| POST | /api/auth/passenger/login | `AuthController` | `Login.jsx` |
| POST | /api/auth/driver/login | `AuthController` | `Login.jsx` |
| POST | /api/passenger/waiting-request | `PassengerController` | `PassengerHome.jsx` |
| GET | /api/passenger/nearby-autos?lat=&lng= | `PassengerController` | `PassengerHome.jsx` (poll) |
| POST | /api/passenger/waiting-request/{requestId}/board | `PassengerController` | `PassengerHome.jsx` |
| GET | /api/passenger/history/{userId} | `PassengerController` | (not used) |
| POST | /api/driver/{driverId}/start-route | `DriverController` | `DriverHome.jsx` |
| POST | /api/driver/{driverId}/end-route | `DriverController` | `DriverHome.jsx` |
| PUT | /api/driver/{driverId}/location | `DriverController` | `DriverHome.jsx` (periodic) |
| PUT | /api/driver/{driverId}/seats | `DriverController` | `DriverHome.jsx` |
| GET | /api/driver/{driverId}/waiting-passengers | `DriverController` | `DriverHome.jsx` (poll) |

Notes:
- Base API URL: `http://localhost:8080/api` (configured in `frontend/src/api/axios.js`).
- Frontend pages are in `frontend/src/pages/`.
