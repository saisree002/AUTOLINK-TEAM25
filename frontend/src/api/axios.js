import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api",
  headers: {
    "Content-Type": "application/json",
  },
});

// Attach the admin key on every request when logged in as admin, so backend
// AdminAuthFilter can verify it. Previously admin routes had no auth at all.
api.interceptors.request.use((config) => {
  if (localStorage.getItem("autolink_role") === "admin") {
    const adminKey = localStorage.getItem("autolink_admin_key");
    if (adminKey) {
      config.headers["X-Admin-Key"] = adminKey;
    }
  }
  return config;
});

export default api;
