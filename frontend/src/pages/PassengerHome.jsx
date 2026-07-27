import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios.js";
import { useToast } from "../components/Toast.jsx";
import RatingModal from "../components/RatingModal.jsx";

export default function PassengerHome() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [user] = useState(() => JSON.parse(localStorage.getItem("autolink_user") || "null"));

  const [pickupLandmark, setPickupLandmark] = useState("");
  const [destination, setDestination] = useState("");
  const [passengerCount, setPassengerCount] = useState(1);
  const [coords, setCoords] = useState(null);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [boardingDriverId, setBoardingDriverId] = useState(null);
  const [bookingForOther, setBookingForOther] = useState(false);
  const [riderName, setRiderName] = useState("");
  const [riderPhone, setRiderPhone] = useState("");
  const [pendingRating, setPendingRating] = useState(null); // {requestId, driverName} - loaded from backend, not localStorage
  const [ratingSubmitting, setRatingSubmitting] = useState(false);
  const [boardedRide, setBoardedRide] = useState(null); // {requestId, shareToken, driverName, destination}
  const [markingArrived, setMarkingArrived] = useState(false);

  const [activeRequest, setActiveRequest] = useState(null); // {id, ...}
  const [nearbyAutos, setNearbyAutos] = useState([]);
  const [villageOptions, setVillageOptions] = useState([]);
  const pollRef = useRef(null);

  useEffect(() => {
    if (!user) {
      navigate("/login");
      return;
    }
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => setCoords({ lat: pos.coords.latitude, lng: pos.coords.longitude }),
        () => {
          // No hardcoded fallback coordinate here on purpose - a wrong
          // "guessed" location (e.g. defaulting to some city) would corrupt
          // driver-passenger matching for anyone outside that city. The
          // backend falls back to geocoding the typed pickup landmark
          // instead, which is far more reliable than a made-up GPS point.
          setCoords(null);
          showToast("Location unavailable - we'll use your pickup landmark instead", "info");
        }
      );
    }

    api.get(`/passenger/${user.id}/pending-rating`)
      .then((res) => {
        if (res.data) {
          setPendingRating({ requestId: res.data.id, driverName: res.data.boardedDriver?.name || "your driver" });
        }
      })
      .catch(() => {}); // 204 No Content throws in some axios configs - either way, no pending rating

    // Villages currently reachable on some active driver's route - shown as
    // suggestions so what's typed here will actually match a stop on a
    // driver's route (matching is by exact village name).
    api.get("/passenger/villages")
      .then((res) => setVillageOptions(res.data || []))
      .catch(() => {});
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [user, navigate]);

  useEffect(() => {
    // Poll nearby autos every 5 seconds once a waiting request is active
    if (activeRequest?.id) {
      fetchNearbyAutos();
      pollRef.current = setInterval(fetchNearbyAutos, 5000);
    }
    return () => clearInterval(pollRef.current);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeRequest]);

  const fetchNearbyAutos = async () => {
    if (!activeRequest?.id) return;
    try {
      const res = await api.get("/passenger/nearby-autos", {
        params: { requestId: activeRequest.id },
      });
      setNearbyAutos(res.data);
    } catch (err) {
      console.error("Failed to fetch nearby autos", err);
    }
  };

  const handleCreateRequest = async (e) => {
    e.preventDefault();
    setError("");
    if (!pickupLandmark.trim() || !destination.trim()) {
      setError("Please enter pickup landmark and destination");
      return;
    }
    const count = Number(passengerCount);
    if (!count || count < 1 || count > 6) {
      setError("Number of people must be between 1 and 6");
      return;
    }
    if (bookingForOther && !riderName.trim()) {
      setError("Please enter the name of the person you're booking for");
      return;
    }
    if (bookingForOther && riderPhone && !/^[6-9][0-9]{9}$/.test(riderPhone)) {
      setError("Enter a valid 10-digit mobile number for the rider, or leave it blank");
      return;
    }
    setSubmitting(true);
    try {
      const res = await api.post("/passenger/waiting-request", {
        userId: user.id,
        pickupLandmark,
        pickupLat: coords?.lat,
        pickupLng: coords?.lng,
        destination,
        passengerCount: count,
        riderName: bookingForOther ? riderName.trim() : undefined,
        riderPhone: bookingForOther && riderPhone ? riderPhone : undefined,
      });
      setActiveRequest(res.data.data);
      setBoardedRide(null);
      setBookingForOther(false);
      setRiderName("");
      setRiderPhone("");
      showToast("You're now visible to nearby drivers", "success");
    } catch (err) {
      setError(err.response?.data?.message || "Failed to create request");
    } finally {
      setSubmitting(false);
    }
  };

  const handleBoard = async (driverId, driverName) => {
    if (boardingDriverId) return; // prevent double-tap / double-submit
    setBoardingDriverId(driverId);
    try {
      await api.post(`/passenger/waiting-request/${activeRequest.id}/board`, { driverId });
      showToast("Boarding confirmed! Have a safe ride 🛺", "success");
      setBoardedRide({
        requestId: activeRequest.id,
        shareToken: activeRequest.shareToken,
        driverName,
        destination: activeRequest.destination,
        pickupLandmark: activeRequest.pickupLandmark,
      });
      setActiveRequest(null);
      setNearbyAutos([]);
      setPickupLandmark("");
      setDestination("");
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to confirm boarding", "error");
    } finally {
      setBoardingDriverId(null);
    }
  };

  const handleMarkArrived = async () => {
    if (!boardedRide || markingArrived) return;
    setMarkingArrived(true);
    try {
      await api.post(`/passenger/waiting-request/${boardedRide.requestId}/arrived`, { userId: user.id });
      // Go straight to the rating prompt - no need to wait for a re-fetch,
      // we already know which ride and which driver.
      setPendingRating({ requestId: boardedRide.requestId, driverName: boardedRide.driverName });
      setBoardedRide(null);
    } catch (err) {
      showToast(err.response?.data?.message || "Couldn't mark arrival", "error");
    } finally {
      setMarkingArrived(false);
    }
  };

  const submitDriverRating = async (rating, feedback) => {
    if (!pendingRating) return;
    setRatingSubmitting(true);
    try {
      await api.post(`/passenger/waiting-request/${pendingRating.requestId}/rate-driver`, {
        raterId: user.id,
        rating,
        feedback,
      });
      showToast("Thanks for rating your ride!", "success");
    } catch (err) {
      showToast(err.response?.data?.message || "Couldn't submit rating", "error");
    } finally {
      setRatingSubmitting(false);
      setPendingRating(null);
    }
  };

  const skipDriverRating = () => {
    setPendingRating(null);
  };

  const handleCancelRequest = async () => {
    if (!activeRequest) return;
    try {
      await api.post(`/passenger/waiting-request/${activeRequest.id}/cancel`, { userId: user.id });
      showToast("Waiting request cancelled", "info");
    } catch (err) {
      console.error("Failed to cancel request on server", err);
      // Even if the server call fails, still clear it locally so the UI isn't stuck.
    } finally {
      setActiveRequest(null);
      setNearbyAutos([]);
    }
  };

  const handleLogout = () => {
    localStorage.clear();
    navigate("/login");
  };

  if (!user) return null;

  return (
    <div className="app-shell">
      <div className="livery-stripe" />
      <div className="topbar">
        <div className="brand"><span className="dot" /> AutoLink</div>
        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
          <span className="role-tag">Passenger</span>
          <button className="btn btn-outline btn-sm" style={{ color: "#fff", borderColor: "#444" }} onClick={handleLogout}>Logout</button>
        </div>
      </div>

      <div className="content">
        <h1 style={{ fontSize: 22, marginBottom: 4 }}>Hello, {user.name} 👋</h1>
        <p style={{ color: "var(--muted)", marginBottom: 18 }}>
          {activeRequest ? "Your waiting request is live - see nearby autos" : "Where are you waiting?"}
        </p>

        {boardedRide && !activeRequest && (
          <div className="card" style={{ background: "#EDF6F0", borderColor: "var(--route-green)", marginBottom: 18 }}>
            <span className="status-pill status-live"><span className="pulse-dot" /> On the way with {boardedRide.driverName}</span>
            {boardedRide.pickupLandmark && (
              <p style={{ marginTop: 10, fontSize: 14 }}>Picked up at <strong>{boardedRide.pickupLandmark}</strong></p>
            )}
            <p style={{ marginTop: 6, fontSize: 14 }}>Heading to <strong>{boardedRide.destination}</strong></p>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              style={{ marginTop: 12 }}
              onClick={handleMarkArrived}
              disabled={markingArrived}
            >
              {markingArrived ? "..." : "✅ I've Reached My Destination"}
            </button>
            {boardedRide.shareToken && (
              <a
                href={`https://wa.me/?text=${encodeURIComponent(
                  `Track my AutoLink ride: ${window.location.origin}/track/${boardedRide.shareToken}`
                )}`}
                target="_blank"
                rel="noopener noreferrer"
                className="btn btn-outline btn-sm"
                style={{ marginTop: 12, marginLeft: 8, display: "inline-block" }}
              >
                📤 Share with family/friends
              </a>
            )}
            <button
              type="button"
              className="btn btn-sm"
              style={{ marginTop: 12, marginLeft: 8, background: "none", border: "none", color: "var(--muted)", textDecoration: "underline", cursor: "pointer" }}
              onClick={() => setBoardedRide(null)}
            >
              Dismiss
            </button>
          </div>
        )}

        {!activeRequest && (
          <form onSubmit={handleCreateRequest}>
            <div className="card">
              <div className="field">
                <label htmlFor="pickup-landmark">Pickup Landmark</label>
                <input
                  id="pickup-landmark"
                  value={pickupLandmark}
                  onChange={(e) => setPickupLandmark(e.target.value)}
                  placeholder="e.g. Pulivendula Kotha Bus Stand"
                  maxLength={255}
                  list="village-options"
                />
              </div>
              <div className="field">
                <label htmlFor="destination">Destination</label>
                <input
                  id="destination"
                  value={destination}
                  onChange={(e) => setDestination(e.target.value)}
                  placeholder="e.g. Vemula"
                  maxLength={255}
                  list="village-options"
                />
                <p style={{ fontSize: 12, color: "var(--muted)", marginTop: 4 }}>
                  Pick from the suggestions - matching is by exact village name against active drivers' routes.
                </p>
              </div>
              <datalist id="village-options">
                {villageOptions.map((v) => (
                  <option key={v} value={v} />
                ))}
              </datalist>
              <div className="field">
                <label htmlFor="passenger-count">Number of People Waiting</label>
                <input
                  id="passenger-count"
                  type="number"
                  inputMode="numeric"
                  min={1}
                  max={6}
                  value={passengerCount}
                  onChange={(e) => setPassengerCount(e.target.value)}
                />
              </div>

              <label style={{ display: "flex", alignItems: "center", gap: 8, fontSize: 14, marginTop: 4, marginBottom: bookingForOther ? 12 : 0, cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked={bookingForOther}
                  onChange={(e) => setBookingForOther(e.target.checked)}
                  style={{ width: 18, height: 18 }}
                />
                Booking for someone else (e.g. parents without a smartphone)
              </label>

              {bookingForOther && (
                <>
                  <div className="field">
                    <label htmlFor="rider-name">Their Name</label>
                    <input
                      id="rider-name"
                      value={riderName}
                      onChange={(e) => setRiderName(e.target.value)}
                      placeholder="Who is actually waiting?"
                      maxLength={100}
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="rider-phone">Their Phone Number (optional)</label>
                    <input
                      id="rider-phone"
                      value={riderPhone}
                      onChange={(e) => setRiderPhone(e.target.value.replace(/\D/g, "").slice(0, 10))}
                      placeholder="10-digit mobile (optional)"
                      maxLength={10}
                      inputMode="numeric"
                    />
                  </div>
                </>
              )}
              {error && <p className="error-text">{error}</p>}
              {!coords && <p style={{ fontSize: 12, color: "var(--muted)" }}>📍 Fetching location...</p>}
            </div>
            <button type="submit" className="btn btn-primary" disabled={submitting || !pickupLandmark.trim() || !destination.trim()}>
              {submitting ? "Sending..." : "I'm Waiting Here"}
            </button>
          </form>
        )}

        {activeRequest && (
          <>
            <div className="card" style={{ background: "#EDF6F0", borderColor: "var(--route-green)" }}>
              <span className="status-pill status-live"><span className="pulse-dot" /> Live waiting request</span>
              <p style={{ marginTop: 10, fontSize: 14 }}>
                <strong>{activeRequest.pickupLandmark}</strong> → {activeRequest.destination} · {activeRequest.passengerCount} people
              </p>
              {activeRequest.riderName && (
                <p style={{ fontSize: 13, color: "var(--muted)", marginTop: 4 }}>
                  For: <strong>{activeRequest.riderName}</strong>
                </p>
              )}
              {activeRequest.shareToken && (
                <a
                  href={`https://wa.me/?text=${encodeURIComponent(
                    `Track my AutoLink ride: ${window.location.origin}/track/${activeRequest.shareToken}`
                  )}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn btn-outline btn-sm"
                  style={{ marginTop: 12, display: "inline-block" }}
                >
                  📤 Share with family/friends
                </a>
              )}
            </div>

            <div className="card-title" style={{ marginTop: 20 }}>Nearby Autos ({nearbyAutos.length})</div>

            {nearbyAutos.length === 0 && (
              <div className="empty-state">
                <p>No nearby autos are active right now.</p>
                <p style={{ fontSize: 12, marginTop: 6 }}>Auto-refreshes every 5 seconds...</p>
              </div>
            )}

            <div className="card-grid">
              {nearbyAutos.map((auto) => (
                <div key={auto.driverId} className="auto-card">
                  <div className="info">
                    <h3>{auto.driverName}</h3>
                    <p className="meta">{auto.vehicleNumber}</p>
                    <div style={{ marginTop: 6, display: "flex", gap: 6, flexWrap: "wrap" }}>
                      <span className="badge badge-seats">{auto.availableSeats}/{auto.totalSeats} seats</span>
                      <span className="badge badge-distance">{auto.distanceKm} km · {auto.etaMinutes} min</span>
                      {auto.averageRating != null && (
                        <span className="badge badge-seats">★ {auto.averageRating}</span>
                      )}
                    </div>
                    {auto.currentLat != null && auto.currentLng != null && (
                      <a
                        href={`https://www.google.com/maps/dir/?api=1&destination=${auto.currentLat},${auto.currentLng}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ fontSize: 12, color: "var(--route-green-dark)", display: "inline-block", marginTop: 6 }}
                      >
                        📍 View live location
                      </a>
                    )}
                  </div>
                  <button
                    className="btn btn-accent btn-sm"
                    onClick={() => handleBoard(auto.driverId, auto.driverName)}
                    disabled={boardingDriverId !== null}
                  >
                    {boardingDriverId === auto.driverId ? "Confirming..." : "Boarded"}
                  </button>
                </div>
              ))}
            </div>

            <button
              className="btn btn-outline"
              style={{ marginTop: 10 }}
              onClick={handleCancelRequest}
            >
              Cancel Waiting Request
            </button>
          </>
        )}
      </div>

      <button
        className="sos-btn"
        aria-label="Send SOS alert"
        onClick={() => showToast("SOS alert sent! (demo) — emergency contacts have been notified.", "error", 5000)}
      >
        SOS
      </button>

      <RatingModal
        open={pendingRating !== null}
        title="Rate your ride"
        subtitle={pendingRating ? `How was your ride with ${pendingRating.driverName}?` : ""}
        onSubmit={submitDriverRating}
        onSkip={skipDriverRating}
        submitting={ratingSubmitting}
      />
    </div>
  );
}
