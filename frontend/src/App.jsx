import { useEffect, useState } from "react";
import {
  getIncidentAnalytics,
  getAllIncidents,
  createIncident,
  getIncidentById,
  updateIncident,
} from "./services/incidentService";
import {
  Activity,
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  LayoutDashboard,
  Server,
  Settings,
  ShieldAlert,
  Zap,
} from "lucide-react";
import "./App.css";

function App() {
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [incidents, setIncidents] = useState([]);
  const [incidentsLoading, setIncidentsLoading] = useState(true);
  const [incidentsError, setIncidentsError] = useState("");
  const [showIncidentForm, setShowIncidentForm] = useState(false);
  const [formData, setFormData] = useState({
    title: "",
    description: "",
    affectedService: "",
    severity: "LOW",
  });
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState("");
  const [selectedIncident, setSelectedIncident] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);

  useEffect(() => {
    getIncidentAnalytics()
      .then((data) => setAnalytics(data))
      .catch((err) => {
        console.error("Analytics API error:", err);
        setError("Unable to load incident analytics.");
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    getAllIncidents()
      .then((data) => setIncidents(data))
      .catch((err) => {
        console.error("Incidents API error:", err);
        setIncidentsError(
          "Unable to load incidents. Check the API connection and response format.",
        );
      })
      .finally(() => setIncidentsLoading(false));
  }, []);

  const handleIncidentSubmit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    setFormError("");

    try {
      await createIncident(formData);

      const [updatedIncidents, updatedAnalytics] = await Promise.all([
        getAllIncidents(),
        getIncidentAnalytics(),
      ]);

      setIncidents(updatedIncidents);
      setAnalytics(updatedAnalytics);

      setFormData({
        title: "",
        description: "",
        affectedService: "",
        severity: "LOW",
      });

      setShowIncidentForm(false);
    } catch (err) {
      console.error("Incident creation failed:", err);
      setFormError(
        err.response?.data?.message ||
          "Unable to create incident. Please try again.",
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewIncident = async (id) => {
    setDetailsLoading(true);
    setSelectedIncident(null);

    try {
      const incident = await getIncidentById(id);
      setSelectedIncident(incident);
    } catch (err) {
      console.error("Failed to fetch incident details:", err);
      setFormError("Unable to load incident details.");
    } finally {
      setDetailsLoading(false);
    }
  };

  const handleStatusUpdate = async (newStatus) => {
    try {
      const updatedIncident = {
        ...selectedIncident,
        status: newStatus,
      };

      await updateIncident(selectedIncident.id, updatedIncident);

      const refreshedIncident = await getIncidentById(selectedIncident.id);
      setSelectedIncident(refreshedIncident);

      const [updatedIncidents, updatedAnalytics] = await Promise.all([
        getAllIncidents(),
        getIncidentAnalytics(),
      ]);

      setIncidents(updatedIncidents);
      setAnalytics(updatedAnalytics);
    } catch (err) {
      console.error("Failed to update incident status:", err);
    }
  };

  const [activePage, setActivePage] = useState("Overview");

  const stats = [
    {
      label: "Total Incidents",
      value: loading ? "..." : (analytics?.totalIncidents ?? 0),
      change: "+12% this week",
      icon: Activity,
      color: "blue",
    },
    {
      label: "Open Incidents",
      value: loading ? "..." : (analytics?.openIncidents ?? 0),
      change: "8 need attention",
      icon: AlertCircle,
      color: "orange",
    },
    {
      label: "Critical Incidents",
      value: loading ? "..." : (analytics?.criticalIncidents ?? 0),
      change: "Requires immediate action",
      icon: AlertTriangle,
      color: "red",
    },
    {
      label: "Resolved Incidents",
      value: loading ? "..." : (analytics?.resolvedIncidents ?? 0),
      change: "76.5% resolution rate",
      icon: CheckCircle2,
      color: "green",
    },
  ];

  if (error) {
    console.error(error);
  }

  return (
    <div className="app-container">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">
            <Zap size={22} />
          </div>
          <span>
            PulseOps <b>AI</b>
          </span>
        </div>

        <div className="sidebar-label">WORKSPACE</div>

        <nav>
          <button
            className={`nav-item ${activePage === "Overview" ? "active" : ""}`}
            onClick={() => setActivePage("Overview")}
          >
            <LayoutDashboard size={19} />
            Overview
          </button>

          <button
            className={`nav-item ${activePage === "Incidents" ? "active" : ""}`}
            onClick={() => setActivePage("Incidents")}
          >
            <ShieldAlert size={19} />
            Incidents
          </button>

          <button
            className={`nav-item ${activePage === "Services" ? "active" : ""}`}
            onClick={() => setActivePage("Services")}
          >
            <Server size={19} />
            Services
          </button>
        </nav>

        <div className="sidebar-bottom">
          <button className="nav-item">
            <Settings size={19} />
            Settings
          </button>
          <div className="user-profile">
            <div className="avatar">HR</div>
            <div>
              <strong>Admin User</strong>
              <small>Engineering Team</small>
            </div>
          </div>
        </div>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div>
            <p className="breadcrumb">Workspace / {activePage}</p>
            <h1>{activePage}</h1>
          </div>

          <div className="topbar-right">
            <span className="system-status">
              <span className="status-dot"></span>
              System Operational
            </span>
            <div className="avatar">HR</div>
          </div>
        </header>

        <section className="welcome-section">
          <div>
            <h2>Good afternoon, Engineer 👋</h2>
            <p>Here's what's happening across your infrastructure today.</p>
          </div>
          <button
            className="primary-button"
            onClick={() => setShowIncidentForm(true)}
          >
            + Create Incident
          </button>
        </section>

        {showIncidentForm && (
          <section className="panel incident-form-panel">
            <div className="panel-header">
              <div>
                <h3>Create New Incident</h3>
                <p>Report an infrastructure issue.</p>
              </div>
              <button
                className="text-button"
                onClick={() => setShowIncidentForm(false)}
              >
                Cancel
              </button>
            </div>

            <form onSubmit={handleIncidentSubmit} className="incident-form">
              <label>Incident Title</label>
              <input
                type="text"
                value={formData.title}
                onChange={(e) =>
                  setFormData({ ...formData, title: e.target.value })
                }
                placeholder="e.g. Payment service unavailable"
                maxLength={150}
                required
              />

              <label>Description</label>
              <textarea
                value={formData.description}
                onChange={(e) =>
                  setFormData({ ...formData, description: e.target.value })
                }
                placeholder="Describe the incident..."
                maxLength={2000}
                required
              />

              <label>Affected Service</label>
              <input
                type="text"
                value={formData.affectedService}
                onChange={(e) =>
                  setFormData({ ...formData, affectedService: e.target.value })
                }
                placeholder="e.g. Payment Service"
                required
              />

              <label>Severity</label>
              <select
                value={formData.severity}
                onChange={(e) =>
                  setFormData({ ...formData, severity: e.target.value })
                }
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>

              {formError && <p className="form-error">{formError}</p>}

              <button
                type="submit"
                className="primary-button"
                disabled={submitting}
              >
                {submitting ? "Creating..." : "Submit Incident"}
              </button>
            </form>
          </section>
        )}

        <section className="stats-grid">
          {stats.map((stat) => {
            const Icon = stat.icon;

            return (
              <div className="stat-card" key={stat.label}>
                <div className={`stat-icon ${stat.color}`}>
                  <Icon size={21} />
                </div>
                <p>{stat.label}</p>
                <h2>{stat.value}</h2>
                <small>{stat.change}</small>
              </div>
            );
          })}
        </section>

        {detailsLoading && <p>Loading incident details...</p>}

        {selectedIncident && (
          <section className="panel incident-form-panel">
            <div className="panel-header">
              <div>
                <h3>Incident Details — INC-{selectedIncident.id}</h3>
                <p>{selectedIncident.title}</p>
              </div>
              <button
                className="text-button"
                onClick={() => setSelectedIncident(null)}
              >
                Close
              </button>
            </div>

            <p>
              <strong>Description:</strong> {selectedIncident.description}
            </p>
            <p>
              <strong>Service:</strong> {selectedIncident.affectedService}
            </p>
            <p>
              <strong>Severity:</strong> {selectedIncident.severity}
            </p>
            <div>
              <strong>Status:</strong>
              <select
                value={selectedIncident.status}
                onChange={(e) => handleStatusUpdate(e.target.value)}
              >
                <option value="OPEN">OPEN</option>
                <option value="IN_PROGRESS">IN_PROGRESS</option>
                <option value="RESOLVED">RESOLVED</option>
              </select>
            </div>
            <p>
              <strong>Created:</strong>{" "}
              {selectedIncident.createdAt
                ? new Date(selectedIncident.createdAt).toLocaleString()
                : "—"}
            </p>
          </section>
        )}

        <section className="content-grid">
          <div className="panel incidents-panel">
            <div className="panel-header">
              <div>
                <h3>Recent Incidents</h3>
                <p>Monitor and manage your latest incidents.</p>
              </div>
              <button className="text-button">View all →</button>
            </div>

            <div className="table-wrapper">
              <table>
                <thead>
                  <tr>
                    <th>INCIDENT</th>
                    <th>SERVICE</th>
                    <th>SEVERITY</th>
                    <th>STATUS</th>
                    <th>CREATED</th>
                  </tr>
                </thead>
                <tbody>
                  {incidentsLoading ? (
                    <tr>
                      <td colSpan="5">Loading incidents...</td>
                    </tr>
                  ) : incidentsError ? (
                    <tr>
                      <td colSpan="5">{incidentsError}</td>
                    </tr>
                  ) : incidents.length === 0 ? (
                    <tr>
                      <td colSpan="5">
                        No incidents found. Create your first incident!
                      </td>
                    </tr>
                  ) : (
                    incidents.map((incident) => (
                      <tr key={incident.id}>
                        <td>
                          <strong
                            onClick={() => handleViewIncident(incident.id)}
                            style={{ cursor: "pointer", color: "#3978f6" }}
                          >
                            {incident.title}
                          </strong>
                          <small>INC-{incident.id}</small>
                        </td>
                        <td>{incident.affectedService}</td>
                        <td>
                          <span
                            className={`badge ${incident.severity.toLowerCase()}`}
                          >
                            {incident.severity}
                          </span>
                        </td>
                        <td>
                          <span
                            className={`status ${incident.status.toLowerCase().replace(" ", "-")}`}
                          >
                            {incident.status}
                          </span>
                        </td>
                        <td>
                          {incident.createdAt
                            ? new Date(incident.createdAt).toLocaleString()
                            : "—"}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>

          <div className="panel health-panel">
            <div className="panel-header">
              <div>
                <h3>Service Health</h3>
                <p>Infrastructure overview</p>
              </div>
            </div>

            {["Payment Service", "Auth Service", "API Gateway", "Database"].map(
              (service, index) => (
                <div className="service-row" key={service}>
                  <div className="service-indicator">
                    <span
                      className={index === 0 ? "warning-dot" : "status-dot"}
                    ></span>
                    <span>{service}</span>
                  </div>
                  <span className={index === 0 ? "degraded" : "operational"}>
                    {index === 0 ? "Degraded" : "Operational"}
                  </span>
                </div>
              ),
            )}
          </div>
        </section>

        <footer>
          <span>PulseOps AI · Incident Intelligence Platform</span>
          <span>Dashboard Preview · v1.0</span>
        </footer>
      </main>
    </div>
  );
}

export default App;
