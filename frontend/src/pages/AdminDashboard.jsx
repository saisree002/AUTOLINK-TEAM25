import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios.js";
import { useToast } from "../components/Toast.jsx";
import ConfirmDialog from "../components/ConfirmDialog.jsx";

export default function AdminDashboard() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [tab, setTab] = useState("reports");
  const [drivers, setDrivers] = useState([]);
  const [users, setUsers] = useState([]);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState(null);
  const [confirmTarget, setConfirmTarget] = useState(null); // { type: 'driver'|'user', id, name }

  useEffect(() => {
    if (localStorage.getItem("autolink_role") !== "admin") {
      navigate("/login");
      return;
    }
    loadAll();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [navigate]);

  const loadAll = async () => {
    setLoading(true);
    try {
      const [driversRes, usersRes, reportRes] = await Promise.all([
        api.get("/admin/drivers"),
        api.get("/admin/users"),
        api.get("/admin/reports"),
      ]);
      setDrivers(driversRes.data);
      setUsers(usersRes.data);
      setReport(reportRes.data);
    } catch (err) {
      console.error("Failed to load admin data", err);
      showToast("Failed to load admin data. Check your admin key and connection.", "error");
    } finally {
      setLoading(false);
    }
  };

  const confirmDelete = async () => {
    if (!confirmTarget) return;
    const { type, id } = confirmTarget;
    setDeletingId(id);
    try {
      await api.delete(`/admin/${type === "driver" ? "drivers" : "users"}/${id}`);
      showToast(`${type === "driver" ? "Driver" : "Passenger"} removed`, "success");
      await loadAll();
    } catch (err) {
      showToast(err.response?.data?.message || "Failed to remove", "error");
    } finally {
      setDeletingId(null);
      setConfirmTarget(null);
    }
  };

  const handleLogout = () => {
    localStorage.clear();
    navigate("/login");
  };

  return (
    <div className="app-shell">
      <div className="livery-stripe" />
      <div className="topbar">
        <div className="brand"><span className="dot" /> AutoLink Admin</div>
        <button className="btn btn-outline btn-sm" style={{ color: "#fff", borderColor: "#444" }} onClick={handleLogout}>Logout</button>
      </div>

      <div className="content" style={{ maxWidth: 640 }}>
        {loading ? (
          <p style={{ textAlign: "center", marginTop: 40, color: "var(--muted)" }}>Loading dashboard...</p>
        ) : (
          <>
            {report && (
              <div className="stat-grid">
                <div className="stat-card"><div className="num">{report.totalUsers}</div><div className="label">Total Passengers</div></div>
                <div className="stat-card"><div className="num">{report.totalDrivers}</div><div className="label">Total Drivers</div></div>
                <div className="stat-card"><div className="num">{report.activeDrivers}</div><div className="label">Active Now</div></div>
                <div className="stat-card"><div className="num">{report.currentlyWaiting}</div><div className="label">Currently Waiting</div></div>
                <div className="stat-card"><div className="num">{report.totalBoarded}</div><div className="label">Total Boarded</div></div>
                <div className="stat-card"><div className="num">{report.totalWaitingRequests}</div><div className="label">All Requests</div></div>
              </div>
            )}

            <div style={{ display: "flex", gap: 8, marginBottom: 16 }}>
              <button className={`btn btn-sm ${tab === "drivers" ? "btn-primary" : "btn-outline"}`} onClick={() => setTab("drivers")}>Drivers</button>
              <button className={`btn btn-sm ${tab === "users" ? "btn-primary" : "btn-outline"}`} onClick={() => setTab("users")}>Passengers</button>
            </div>

            {tab === "drivers" && (
              <>
                {drivers.length === 0 && <div className="empty-state">No drivers have registered yet.</div>}
                {drivers.map((d) => (
                  <div key={d.id} className="auto-card">
                    <div className="info">
                      <h3>{d.name}</h3>
                      <p className="meta">{d.vehicleNumber} · {d.phone}</p>
                      <div style={{ marginTop: 6, display: "flex", gap: 6 }}>
                        <span className={`status-pill ${d.routeActive ? "status-live" : "status-offline"}`}>
                          {d.routeActive ? "Active" : "Inactive"}
                        </span>
                        <span className="badge badge-seats">{d.availableSeats}/{d.totalSeats} seats</span>
                      </div>
                    </div>
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={() => setConfirmTarget({ type: "driver", id: d.id, name: d.name })}
                      disabled={deletingId === d.id}
                    >
                      {deletingId === d.id ? "Removing..." : "Remove"}
                    </button>
                  </div>
                ))}
              </>
            )}

            {tab === "users" && (
              <>
                {users.length === 0 && <div className="empty-state">No passengers have registered yet.</div>}
                {users.map((u) => (
                  <div key={u.id} className="auto-card">
                    <div className="info">
                      <h3>{u.name}</h3>
                      <p className="meta">{u.phone}</p>
                    </div>
                    <button
                      className="btn btn-danger btn-sm"
                      onClick={() => setConfirmTarget({ type: "user", id: u.id, name: u.name })}
                      disabled={deletingId === u.id}
                    >
                      {deletingId === u.id ? "Removing..." : "Remove"}
                    </button>
                  </div>
                ))}
              </>
            )}
          </>
        )}
      </div>

      <ConfirmDialog
        open={confirmTarget !== null}
        title="Remove?"
        message={
          confirmTarget?.type === "driver"
            ? `Ee driver ni remove cheyala? (${confirmTarget?.name})`
            : `Ee user ni remove cheyala? (${confirmTarget?.name})`
        }
        confirmLabel="Remove"
        danger
        onConfirm={confirmDelete}
        onCancel={() => setConfirmTarget(null)}
      />
    </div>
  );
}
