import { Routes, Route, Navigate } from "react-router-dom";
import Login from "./pages/Login.jsx";
import PassengerHome from "./pages/PassengerHome.jsx";
import DriverHome from "./pages/DriverHome.jsx";
import AdminDashboard from "./pages/AdminDashboard.jsx";
import TrackRide from "./pages/TrackRide.jsx";
import ErrorBoundary from "./components/ErrorBoundary.jsx";
import { ToastProvider } from "./components/Toast.jsx";

function App() {
  return (
    <ErrorBoundary>
      <ToastProvider>
        <Routes>
          <Route path="/" element={<Navigate to="/login" replace />} />
          <Route path="/login" element={<Login />} />
          <Route path="/passenger" element={<PassengerHome />} />
          <Route path="/driver" element={<DriverHome />} />
          <Route path="/admin" element={<AdminDashboard />} />
          <Route path="/track/:token" element={<TrackRide />} />
        </Routes>
      </ToastProvider>
    </ErrorBoundary>
  );
}

export default App;
