import { useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios.js";

const PHONE_REGEX = /^[6-9][0-9]{9}$/;

export default function Login() {
  const navigate = useNavigate();
  const [role, setRole] = useState("passenger");
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [vehicleNumber, setVehicleNumber] = useState("");
  const [routeOrigin, setRouteOrigin] = useState("");
  const [routeDestination, setRouteDestination] = useState("");
  const [viaStopsText, setViaStopsText] = useState("");
  const [adminKey, setAdminKey] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const handlePhoneChange = (e) => {
    // Only allow digits, matches the backend's 10-digit mobile number pattern
    const digitsOnly = e.target.value.replace(/\D/g, "").slice(0, 10);
    setPhone(digitsOnly);
  };

  const handleLogin = async (e) => {
    e.preventDefault();
    setError("");

    if (role === "admin") {
      if (!adminKey.trim()) {
        setError("Please enter the admin key");
        return;
      }
      setLoading(true);
      try {
        await api.post("/auth/admin/login", { key: adminKey });
        localStorage.setItem("autolink_role", "admin");
        localStorage.setItem("autolink_admin_key", adminKey);
        navigate("/admin");
      } catch (err) {
        setError(err.response?.data?.message || "Invalid admin key");
      } finally {
        setLoading(false);
      }
      return;
    }

    if (!name.trim()) {
      setError("Please enter your name");
      return;
    }
    if (!PHONE_REGEX.test(phone)) {
      setError("Enter a valid 10-digit mobile number (starting 6-9)");
      return;
    }

    if (role === "driver") {
      if (!vehicleNumber.trim()) {
        setError("Vehicle number is required");
        return;
      }
      if (!routeOrigin.trim() || !routeDestination.trim()) {
        setError("Please enter where your route starts and ends (e.g. Gotur to Pulivendula)");
        return;
      }
    }

    setLoading(true);
    try {
      if (role === "passenger") {
        const res = await api.post("/auth/passenger/login", { name: name.trim(), phone });
        localStorage.setItem("autolink_role", "passenger");
        localStorage.setItem("autolink_user", JSON.stringify(res.data.data));
        navigate("/passenger");
      } else {
        const viaStops = viaStopsText
          .split(",")
          .map((v) => v.trim())
          .filter((v) => v.length > 0);
        const res = await api.post("/auth/driver/login", {
          name: name.trim(), phone, vehicleNumber: vehicleNumber.trim(),
          routeOrigin: routeOrigin.trim(), routeDestination: routeDestination.trim(),
          viaStops, totalSeats: 10,
        });
        localStorage.setItem("autolink_role", "driver");
        localStorage.setItem("autolink_driver", JSON.stringify(res.data.data));
        navigate("/driver");
      }
    } catch (err) {
      setError(err.response?.data?.message || "Login failed, please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="app-shell">
      <div className="livery-stripe" />
      <div className="topbar">
        <div className="brand"><span className="dot" /> AutoLink</div>
      </div>

      <div className="content">
        <h1 style={{ fontSize: 26, marginBottom: 4 }}>Welcome</h1>
        <p style={{ color: "var(--muted)", marginBottom: 22 }}>
          Connecting Villages Through Smart Shared Mobility
        </p>

        <div className="role-grid">
          <button
            type="button"
            className={`role-btn ${role === "passenger" ? "active" : ""}`}
            onClick={() => setRole("passenger")}
          >
            <span className="emoji">🧍</span>Passenger
          </button>
          <button
            type="button"
            className={`role-btn ${role === "driver" ? "active" : ""}`}
            onClick={() => setRole("driver")}
          >
            <span className="emoji">🛺</span>Driver
          </button>
        </div>

        <button
          type="button"
          onClick={() => setRole("admin")}
          style={{
            background: "none", border: "none", color: "var(--muted)",
            fontSize: 13, marginBottom: 18, cursor: "pointer", textDecoration: "underline",
          }}
        >
          Need admin login?
        </button>

        {role !== "admin" && (
          <form onSubmit={handleLogin}>
            <div className="card">
              <div className="field">
                <label htmlFor="login-name">Full Name</label>
                <input id="login-name" value={name} onChange={(e) => setName(e.target.value)} placeholder="Your full name" maxLength={100} />
              </div>
              <div className="field">
                <label htmlFor="login-phone">Phone Number</label>
                <input
                  id="login-phone"
                  value={phone}
                  onChange={handlePhoneChange}
                  placeholder="10-digit mobile"
                  maxLength={10}
                  inputMode="numeric"
                  autoComplete="tel"
                />
              </div>
              {role === "driver" && (
                <>
                  <div className="field">
                    <label htmlFor="login-vehicle">Vehicle Number</label>
                    <input id="login-vehicle" value={vehicleNumber} onChange={(e) => setVehicleNumber(e.target.value)} placeholder="TS09AB1234" maxLength={20} />
                  </div>
                  <div className="field">
                    <label htmlFor="login-route-origin">Route Starts From</label>
                    <input
                      id="login-route-origin"
                      value={routeOrigin}
                      onChange={(e) => setRouteOrigin(e.target.value)}
                      placeholder="e.g. Gotur"
                      maxLength={255}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="login-route-dest">Route Ends At</label>
                    <input
                      id="login-route-dest"
                      value={routeDestination}
                      onChange={(e) => setRouteDestination(e.target.value)}
                      placeholder="e.g. Pulivendula"
                      maxLength={255}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="login-via-stops">Villages Along the Way (optional, in order)</label>
                    <input
                      id="login-via-stops"
                      value={viaStopsText}
                      onChange={(e) => setViaStopsText(e.target.value)}
                      placeholder="e.g. Village A, Village B, Village C"
                      maxLength={1000}
                    />
                    <p style={{ fontSize: 12, color: "var(--muted)", marginTop: 4 }}>
                      List every village your route passes through, separated by commas, in travel order.
                      Passengers boarding or getting down at any of these villages - including your start
                      and end points - will see your auto automatically.
                    </p>
                  </div>
                </>
              )}
              {error && <p className="error-text">{error}</p>}
            </div>
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? "Logging in..." : `Continue as ${role === "passenger" ? "Passenger" : "Driver"}`}
            </button>
          </form>
        )}

        {role === "admin" && (
          <form onSubmit={handleLogin}>
            <div className="card">
              <div className="field">
                <label htmlFor="admin-key">Admin Key</label>
                <input
                  id="admin-key"
                  type="password"
                  value={adminKey}
                  onChange={(e) => setAdminKey(e.target.value)}
                  placeholder="Enter admin key"
                  autoComplete="off"
                />
              </div>
              {error && <p className="error-text">{error}</p>}
            </div>
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? "Verifying..." : "Enter Admin Dashboard"}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
