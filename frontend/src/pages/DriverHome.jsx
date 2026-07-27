import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios.js";
import { useToast } from "../components/Toast.jsx";
import RatingModal from "../components/RatingModal.jsx";

export default function DriverHome() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [driver, setDriver] = useState(() => JSON.parse(localStorage.getItem("autolink_driver") || "null"));
  const [routeActive, setRouteActive] = useState(false);
  const [availableSeats, setAvailableSeats] = useState(driver?.availableSeats ?? driver?.totalSeats ?? 10);
  const [waitingPassengers, setWaitingPassengers] = useState([]);
  const [recentBoardings, setRecentBoardings] = useState([]);
  const [ratingTarget, setRatingTarget] = useState(null); // { requestId, passengerName }
  const [ratingSubmitting, setRatingSubmitting] = useState(false);
  const [locationStatus, setLocationStatus] = useState("Route inactive");
  const [loadingDriver, setLoadingDriver] = useState(true);
  const [hasFetchedDriver, setHasFetchedDriver] = useState(false);
  const [togglingRoute, setTogglingRoute] = useState(false);

  // Smart Route Recommendation
  const [showDemand, setShowDemand] = useState(false);
  const [demandRoutes, setDemandRoutes] = useState([]);
  const [demandLoading, setDemandLoading] = useState(false);
  const [pendingRoute, setPendingRoute] = useState(null); // { source, destination } chosen from a demand card, awaiting confirm
  const [savingRoute, setSavingRoute] = useState(false);

  const locationIntervalRef = useRef(null);
  const passengerPollRef = useRef(null);
  const boardingsPollRef = useRef(null);

  useEffect(() => {
    if (!driver) {
      navigate("/login");
      return;
    }

    if (!hasFetchedDriver && driver?.id) {
      const refreshDriver = async () => {
        try {
          const res = await api.get(`/driver/${driver.id}`);
          setDriver(res.data.data);
          localStorage.setItem("autolink_driver", JSON.stringify(res.data.data));
        } catch (err) {
          localStorage.removeItem("autolink_driver");
          localStorage.removeItem("autolink_role");
          navigate("/login");
        } finally {
          setLoadingDriver(false);
          setHasFetchedDriver(true);
        }
      };
      refreshDriver();
    } else if (!driver?.id) {
      setLoadingDriver(false);
      setHasFetchedDriver(true);
    }
  }, [driver, hasFetchedDriver, navigate]);

  useEffect(() => {
    if (driver) {
      setRouteActive(driver.routeActive ?? false);
    }
  }, [driver]);

  useEffect(() => {
    if (driver && !loadingDriver) {
      setAvailableSeats(driver.availableSeats ?? driver.totalSeats ?? 10);
    }
  }, [driver, loadingDriver]);

  useEffect(() => {
    if (routeActive) {
      updateLocationOnce();
      locationIntervalRef.current = setInterval(updateLocationOnce, 7000);
      fetchWaitingPassengers();
      passengerPollRef.current = setInterval(fetchWaitingPassengers, 5000);
      fetchRecentBoardings();
      boardingsPollRef.current = setInterval(fetchRecentBoardings, 8000);
    } else {
      clearInterval(locationIntervalRef.current);
      clearInterval(passengerPollRef.current);
      clearInterval(boardingsPollRef.current);
      setWaitingPassengers([]);
    }
    return () => {
      clearInterval(locationIntervalRef.current);
      clearInterval(passengerPollRef.current);
      clearInterval(boardingsPollRef.current);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [routeActive]);

  const updateLocationOnce = () => {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        const { latitude, longitude } = pos.coords;
        try {
          await api.put(`/driver/${driver.id}/location`, { lat: latitude, lng: longitude });
          setLocationStatus(`Live · updated just now`);
        } catch (err) {
          setLocationStatus("Location update failed");
        }
      },
      () => setLocationStatus("Location permission denied"),
      { enableHighAccuracy: true }
    );
  };

  const fetchWaitingPassengers = async () => {
    try {
      const res = await api.get(`/driver/${driver.id}/waiting-passengers`);
      setWaitingPassengers(res.data);
    } catch (err) {
      console.error("Failed to fetch waiting passengers", err);
    }
  };

  const fetchRecentBoardings = async () => {
    try {
      const res = await api.get(`/driver/${driver.id}/recent-boardings`);
      setRecentBoardings(res.data);
    } catch (err) {
      console.error("Failed to fetch recent boardings", err);
    }
  };

  const submitPassengerRating = async (rating, feedback) => {
    if (!ratingTarget) return;
    setRatingSubmitting(true);
    try {
      await api.post(`/driver/${driver.id}/waiting-request/${ratingTarget.requestId}/rate-passenger`, {
        raterId: driver.id,
        rating,
        feedback,
      });
      showToast("Rating submitted", "success");
      fetchRecentBoardings();
    } catch (err) {
      showToast(err.response?.data?.message || "Couldn't submit rating", "error");
    } finally {
      setRatingSubmitting(false);
      setRatingTarget(null);
    }
  };

  const toggleRoute = async () => {
    if (togglingRoute) return;
    if (!driver?.id) {
      showToast("Driver session missing. Please login again.", "error");
      localStorage.removeItem("autolink_driver");
      localStorage.removeItem("autolink_role");
      navigate("/login");
      return;
    }

    setTogglingRoute(true);
    try {
      if (!routeActive) {
        const res = await api.post(`/driver/${driver.id}/start-route`);
        setDriver(res.data.data);
        localStorage.setItem("autolink_driver", JSON.stringify(res.data.data));
        setRouteActive(true);
        showToast("Route started - you're now visible to passengers", "success");
      } else {
        const res = await api.post(`/driver/${driver.id}/end-route`);
        setDriver(res.data.data);
        localStorage.setItem("autolink_driver", JSON.stringify(res.data.data));
        setRouteActive(false);
        setLocationStatus("Route inactive");
        showToast("Route ended", "info");
      }
    } catch (err) {
      showToast(err.response?.data?.message || "Action failed", "error");
    } finally {
      setTogglingRoute(false);
    }
  };

  const handleSeatChange = async (delta) => {
    const newSeats = Math.max(0, Math.min(driver.totalSeats, availableSeats + delta));
    setAvailableSeats(newSeats);
    try {
      await api.put(`/driver/${driver.id}/seats`, { availableSeats: newSeats });
    } catch (err) {
      showToast(err.response?.data?.message || "Seat update failed", "error");
      setAvailableSeats(driver.availableSeats ?? driver.totalSeats ?? 10); // revert optimistic update
    }
  };

  const handleLogout = () => {
    localStorage.clear();
    navigate("/login");
  };

  // ===== Smart Route Recommendation =====

  const openRouteDemand = async () => {
    setShowDemand(true);
    setDemandLoading(true);
    try {
      const res = await api.get("/driver/route-demand");
      setDemandRoutes(res.data || []);
    } catch (err) {
      showToast(err.response?.data?.message || "Couldn't load route demand", "error");
    } finally {
      setDemandLoading(false);
    }
  };

  const selectDemandRoute = (route) => {
    setPendingRoute({ source: route.source, destination: route.destination });
  };

  const confirmRouteSelection = async () => {
    if (!pendingRoute || !pendingRoute.source.trim() || !pendingRoute.destination.trim()) return;
    setSavingRoute(true);
    try {
      const res = await api.put(`/driver/${driver.id}/route`, {
        routeOrigin: pendingRoute.source.trim(),
        routeDestination: pendingRoute.destination.trim(),
      });
      setDriver(res.data.data);
      localStorage.setItem("autolink_driver", JSON.stringify(res.data.data));
      showToast("Route updated - ready to start", "success");
      setPendingRoute(null);
      setShowDemand(false);
    } catch (err) {
      showToast(err.response?.data?.message || "Couldn't update route", "error");
    } finally {
      setSavingRoute(false);
    }
  };

  const demandBadge = (level) => {
    if (level === "High") return { icon: "🔥", className: "badge-danger" };
    if (level === "Medium") return { icon: "🟡", className: "badge-seats" };
    return { icon: "🟢", className: "badge-distance" };
  };

  if (!driver) return null;

  if (loadingDriver) {
    return (
      <div className="app-shell">
        <div className="livery-stripe" />
        <div className="topbar">
          <div className="brand"><span className="dot" /> AutoLink</div>
        </div>
        <div className="content">
          <p style={{ textAlign: "center", marginTop: 40, color: "var(--muted)" }}>Loading your dashboard...</p>
        </div>
      </div>
    );
  }

  return (
    <div className="app-shell">
      <div className="livery-stripe" />
      <div className="topbar">
        <div className="brand"><span className="dot" /> AutoLink</div>
        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
          <span className="role-tag" style={{ background: "var(--auto-yellow)", color: "var(--ink)" }}>Driver</span>
          <button className="btn btn-outline btn-sm" style={{ color: "#fff", borderColor: "#444" }} onClick={handleLogout}>Logout</button>
        </div>
      </div>

      <div className="content">
        <h1 style={{ fontSize: 22, marginBottom: 4 }}>{driver.name}</h1>
        <p style={{ color: "var(--muted)", marginBottom: 18 }}>
          {driver.vehicleNumber}
          {driver.averageRating != null && (
            <span className="badge badge-seats" style={{ marginLeft: 8 }}>★ {driver.averageRating} ({driver.ratingCount})</span>
          )}
        </p>

        <div className="card">
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
            <span className={`status-pill ${routeActive ? "status-live" : "status-offline"}`}>
              {routeActive && <span className="pulse-dot" />} {routeActive ? "Route Active" : "Route Inactive"}
            </span>
            <button
              className={`btn btn-sm ${routeActive ? "btn-danger" : "btn-primary"}`}
              onClick={toggleRoute}
              disabled={togglingRoute}
            >
              {togglingRoute ? "..." : routeActive ? "End Route" : "Start Route"}
            </button>
          </div>
          <p style={{ marginTop: 10, fontSize: 14, color: "var(--muted)" }}>
            Route: <strong>{driver.routeName || "Not set"}</strong>
          </p>
          {routeActive && <p style={{ fontSize: 12, color: "var(--muted)", marginTop: 10 }}>📍 {locationStatus}</p>}

          {!routeActive && (
            <button
              className="btn btn-outline btn-sm"
              style={{ marginTop: 12, width: "100%" }}
              onClick={openRouteDemand}
            >
              🔎 Check Route Demand
            </button>
          )}
        </div>

        {!routeActive && showDemand && (
          <div className="card">
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <div className="card-title" style={{ marginBottom: 0 }}>Route Demand</div>
              <button className="btn btn-outline btn-sm" onClick={() => { setShowDemand(false); setPendingRoute(null); }}>Close</button>
            </div>
            <p style={{ fontSize: 12, color: "var(--muted)", marginTop: 4, marginBottom: 12 }}>
              Passengers currently waiting, grouped by route - pick the one with the most demand.
            </p>

            {demandLoading && <p style={{ color: "var(--muted)", fontSize: 14 }}>Loading demand...</p>}

            {!demandLoading && demandRoutes.length === 0 && (
              <div className="empty-state">
                <p>No passengers are waiting anywhere right now.</p>
              </div>
            )}

            {!demandLoading && demandRoutes.length > 0 && (
              <div className="card-grid">
                {demandRoutes.map((route) => {
                  const { icon, className } = demandBadge(route.demandLevel);
                  return (
                    <div key={`${route.source}-${route.destination}`} className="auto-card">
                      <div className="info">
                        <h3>{route.source} → {route.destination}</h3>
                        <p className="meta">{route.waitingCount} passenger{route.waitingCount === 1 ? "" : "s"} waiting</p>
                        <span className={`badge ${className}`} style={{ marginTop: 6 }}>
                          {icon} {route.demandLevel}
                        </span>
                      </div>
                      <button className="btn btn-primary btn-sm" onClick={() => selectDemandRoute(route)}>
                        Select Route
                      </button>
                    </div>
                  );
                })}
              </div>
            )}

            {pendingRoute && (
              <div style={{ marginTop: 16, paddingTop: 16, borderTop: "1px solid var(--border, #eee)" }}>
                <div className="card-title" style={{ marginBottom: 8 }}>Confirm Route</div>
                <div className="field">
                  <label htmlFor="pending-source">Starting point</label>
                  <input
                    id="pending-source"
                    value={pendingRoute.source}
                    onChange={(e) => setPendingRoute({ ...pendingRoute, source: e.target.value })}
                  />
                </div>
                <div className="field">
                  <label htmlFor="pending-destination">Ending point</label>
                  <input
                    id="pending-destination"
                    value={pendingRoute.destination}
                    onChange={(e) => setPendingRoute({ ...pendingRoute, destination: e.target.value })}
                  />
                </div>
                <button
                  className="btn btn-primary btn-sm"
                  style={{ width: "100%", marginTop: 4 }}
                  onClick={confirmRouteSelection}
                  disabled={savingRoute}
                >
                  {savingRoute ? "Saving..." : "Set as My Route"}
                </button>
              </div>
            )}
          </div>
        )}

        <div className="card">
          <div className="card-title">Available Seats</div>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "center", gap: 20 }}>
            <button className="btn btn-outline btn-sm" onClick={() => handleSeatChange(-1)} disabled={availableSeats <= 0}>−</button>
            <span style={{ fontFamily: "'Space Grotesk', sans-serif", fontSize: 28, fontWeight: 700 }}>
              {availableSeats}<span style={{ fontSize: 16, color: "var(--muted)" }}>/{driver.totalSeats}</span>
            </span>
            <button className="btn btn-outline btn-sm" onClick={() => handleSeatChange(1)} disabled={availableSeats >= driver.totalSeats}>+</button>
          </div>
        </div>

        {routeActive && (
          <>
            <div className="card-title" style={{ marginTop: 20 }}>Waiting Passengers ({waitingPassengers.length})</div>

            {waitingPassengers.length === 0 && (
              <div className="empty-state">
                <p>No one is waiting nearby right now.</p>
                <p style={{ fontSize: 12, marginTop: 6 }}>Auto-refreshes every 5 seconds...</p>
              </div>
            )}

            <div className="card-grid">
              {waitingPassengers.map((p) => (
                <div key={p.requestId} className="auto-card">
                  <div className="info">
                    <h3>{p.pickupLandmark} → {p.destination}</h3>
                    <p className="meta">{p.passengerName} · {p.passengerCount} people</p>
                    <div style={{ marginTop: 6, display: "flex", gap: 6, flexWrap: "wrap", alignItems: "center" }}>
                      <span className="badge badge-distance">{p.distanceKm >= 0 ? `${p.distanceKm} km away` : "distance unknown"}</span>
                      {p.pickupLat != null && p.pickupLng != null && (
                        <a
                          href={`https://www.google.com/maps/dir/?api=1&destination=${p.pickupLat},${p.pickupLng}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{ fontSize: 12, color: "var(--route-green-dark)" }}
                        >
                          📍 Navigate
                        </a>
                      )}
                    </div>
                  </div>
                </div>
              ))}
            </div>

            {recentBoardings.length > 0 && (
              <>
                <div className="card-title" style={{ marginTop: 20 }}>Recent Boardings</div>
                <div className="card-grid">
                  {recentBoardings.map((r) => (
                    <div key={r.id} className="auto-card">
                      <div className="info">
                        <h3>{r.pickupLandmark} → {r.destination}</h3>
                        <p className="meta">{r.displayRiderName} · {r.passengerCount} people</p>
                        {r.passengerRating != null && (
                          <span className="badge badge-seats" style={{ marginTop: 6 }}>★ Rated {r.passengerRating}/5</span>
                        )}
                      </div>
                      {r.passengerRating == null && (
                        <button
                          className="btn btn-outline btn-sm"
                          onClick={() => setRatingTarget({ requestId: r.id, passengerName: r.displayRiderName })}
                        >
                          Rate Passenger
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              </>
            )}
          </>
        )}
      </div>

      <RatingModal
        open={ratingTarget !== null}
        title="Rate this passenger"
        subtitle={ratingTarget ? `How was your ride with ${ratingTarget.passengerName}?` : ""}
        onSubmit={submitPassengerRating}
        onSkip={() => setRatingTarget(null)}
        submitting={ratingSubmitting}
      />
    </div>
  );
}
