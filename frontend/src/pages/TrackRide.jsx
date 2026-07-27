import { useEffect, useRef, useState } from "react";
import { useParams } from "react-router-dom";
import api from "../api/axios.js";

const STATUS_LABEL = {
  WAITING: "Waiting for an auto",
  BOARDED: "On the way",
  CANCELLED: "Ride cancelled",
};

export default function TrackRide() {
  const { token } = useParams();
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const pollRef = useRef(null);

  useEffect(() => {
    const fetchStatus = async () => {
      try {
        const res = await api.get(`/track/${token}`);
        setData(res.data);
        setError("");
      } catch (err) {
        setError(err.response?.data?.message || "This tracking link is invalid or has expired.");
      } finally {
        setLoading(false);
      }
    };
    fetchStatus();
    pollRef.current = setInterval(fetchStatus, 6000);
    return () => clearInterval(pollRef.current);
  }, [token]);

  return (
    <div className="app-shell">
      <div className="livery-stripe" />
      <div className="topbar">
        <div className="brand"><span className="dot" /> AutoLink</div>
        <span className="badge" style={{ background: "var(--bg)" }}>Live Tracking</span>
      </div>

      <div className="content">
        {loading && <p style={{ textAlign: "center", marginTop: 40, color: "var(--muted)" }}>Loading ride status...</p>}

        {!loading && error && (
          <div className="card" style={{ textAlign: "center" }}>
            <p>{error}</p>
          </div>
        )}

        {!loading && data && (
          <>
            <h1 style={{ fontSize: 22, marginBottom: 4 }}>{data.passengerName}'s Ride</h1>
            <p style={{ color: "var(--muted)", marginBottom: 18 }}>
              {data.pickupLandmark} → {data.destination}
            </p>

            <div className="card">
              <span className={`badge ${data.status === "BOARDED" ? "badge-seats" : ""}`}>
                {STATUS_LABEL[data.status] || data.status}
              </span>

              {data.status === "BOARDED" && (
                <div style={{ marginTop: 14 }}>
                  <p style={{ fontWeight: 700, fontSize: 16 }}>{data.driverName}</p>
                  <p className="meta" style={{ color: "var(--muted)" }}>{data.vehicleNumber}</p>
                  {data.currentLat != null && data.currentLng != null && (
                    <a
                      href={`https://www.google.com/maps/dir/?api=1&destination=${data.currentLat},${data.currentLng}`}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="btn btn-outline btn-sm"
                      style={{ marginTop: 10, display: "inline-block" }}
                    >
                      📍 View live location
                    </a>
                  )}
                </div>
              )}

              {data.status === "WAITING" && (
                <p style={{ marginTop: 10, fontSize: 14, color: "var(--muted)" }}>
                  Still waiting for an auto to arrive. This page refreshes automatically.
                </p>
              )}
            </div>

            <p style={{ textAlign: "center", fontSize: 12, color: "var(--muted)", marginTop: 20 }}>
              Shared via AutoLink · updates every few seconds
            </p>
          </>
        )}
      </div>
    </div>
  );
}
