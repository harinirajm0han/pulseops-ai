import { useCallback, useEffect, useMemo, useState } from "react";
import {
  getIncidentAnalytics,
  getAllIncidents,
  createIncident,
  getIncidentById,
  updateIncident,
  deleteIncident,
} from "./services/incidentService";
import {
  Activity,
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  LayoutDashboard,
  Server,
  ShieldAlert,
  Search,
  Plus,
  Pencil,
  Trash2,
  X,
  RefreshCw,
} from "lucide-react";
import "./App.css";

const SERVICE_NAMES = [
  "Payment Service",
  "Auth Service",
  "API Gateway",
  "Database",
];

const EMPTY_FORM = {
  title: "",
  description: "",
  affectedService: "",
  severity: "LOW",
};

function App() {
  const [activePage, setActivePage] = useState("Overview");
  const [analytics, setAnalytics] = useState(null);
  const [incidents, setIncidents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [incidentsLoading, setIncidentsLoading] = useState(true);
  const [pageError, setPageError] = useState("");

  const [showIncidentForm, setShowIncidentForm] = useState(false);
  const [editingIncident, setEditingIncident] = useState(null);
  const [formData, setFormData] = useState(EMPTY_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState("");

  const [selectedIncident, setSelectedIncident] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [actionError, setActionError] = useState("");

  const [searchTerm, setSearchTerm] = useState("");
  const [severityFilter, setSeverityFilter] = useState("ALL");

  const refreshData = useCallback(async () => {
    const [incidentData, analyticsData] = await Promise.all([
      getAllIncidents(),
      getIncidentAnalytics(),
    ]);

    setIncidents(incidentData);
    setAnalytics(analyticsData);
    setPageError("");
  }, []);

  useEffect(() => {
    const loadDashboard = async () => {
      try {
        await refreshData();
      } catch (err) {
        console.error("Dashboard loading failed:", err);
        setPageError("Unable to load dashboard data. Check the backend.");
      } finally {
        setLoading(false);
        setIncidentsLoading(false);
      }
    };

    loadDashboard();
  }, [refreshData]);

  const handleRefresh = async () => {
    try {
      setPageError("");
      await refreshData();
    } catch (err) {
      console.error("Dashboard refresh failed:", err);
      setPageError("Unable to refresh dashboard data.");
    }
  };

  const openCreateForm = () => {
    setEditingIncident(null);
    setFormData(EMPTY_FORM);
    setFormError("");
    setShowIncidentForm(true);
  };

  const openEditForm = (incident) => {
    setEditingIncident(incident);
    setFormData({
      title: incident.title,
      description: incident.description,
      affectedService: incident.affectedService,
      severity: incident.severity,
      status: incident.status,
    });
    setFormError("");
    setShowIncidentForm(true);
  };

  const handleFormSubmit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    setFormError("");

    try {
      if (editingIncident) {
        await updateIncident(editingIncident.id, {
          ...editingIncident,
          ...formData,
        });
      } else {
        await createIncident(formData);
      }

      await refreshData();

      if (selectedIncident) {
        const refreshed = await getIncidentById(selectedIncident.id);
        setSelectedIncident(refreshed);
      }

      setShowIncidentForm(false);
      setEditingIncident(null);
      setFormData(EMPTY_FORM);
    } catch (err) {
      console.error("Incident save failed:", err);
      setFormError(
        err.response?.data?.message ||
          "Unable to save incident. Please try again.",
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewIncident = async (id) => {
    setDetailsLoading(true);
    setSelectedIncident(null);
    setActionError("");

    try {
      const incident = await getIncidentById(id);
      setSelectedIncident(incident);
    } catch (err) {
      console.error("Incident details failed:", err);
      setActionError("Unable to load incident details.");
    } finally {
      setDetailsLoading(false);
    }
  };

  const handleStatusUpdate = async (newStatus) => {
    if (!selectedIncident) return;

    try {
      await updateIncident(selectedIncident.id, {
        ...selectedIncident,
        status: newStatus,
      });

      const refreshed = await getIncidentById(selectedIncident.id);
      setSelectedIncident(refreshed);
      await refreshData();
      setActionError("");
    } catch (err) {
      console.error("Status update failed:", err);
      setActionError("Unable to update incident status.");
    }
  };

  const handleDeleteIncident = async (incident) => {
    const confirmed = window.confirm(
      `Delete incident "${incident.title}"? This action cannot be undone.`,
    );

    if (!confirmed) return;

    try {
      await deleteIncident(incident.id);

      if (selectedIncident?.id === incident.id) {
        setSelectedIncident(null);
      }

      await refreshData();
      setActionError("");
    } catch (err) {
      console.error("Incident deletion failed:", err);
      setActionError("Unable to delete incident.");
    }
  };

  const filteredIncidents = useMemo(() => {
    return incidents.filter((incident) => {
      const matchesSearch = [
        incident.title,
        incident.description,
        incident.affectedService,
        String(incident.id),
      ]
        .join(" ")
        .toLowerCase()
        .includes(searchTerm.toLowerCase());

      const matchesSeverity =
        severityFilter === "ALL" || incident.severity === severityFilter;

      return matchesSearch && matchesSeverity;
    });
  }, [incidents, searchTerm, severityFilter]);

  const serviceInventory = useMemo(() => {
    return SERVICE_NAMES.map((name) => {
      const related = incidents.filter(
        (incident) =>
          incident.affectedService?.toLowerCase() === name.toLowerCase(),
      );
      const active = related.filter(
        (incident) => incident.status !== "RESOLVED",
      );
      const critical = active.some(
        (incident) =>
          incident.severity === "CRITICAL" || incident.severity === "HIGH",
      );

      return {
        name,
        totalIncidents: related.length,
        activeIncidents: active.length,
        status: critical ? "Degraded" : "Operational",
      };
    });
  }, [incidents]);

  const stats = [
    {
      label: "Total Incidents",
      value: analytics?.totalIncidents ?? 0,
      icon: Activity,
      color: "blue",
    },
    {
      label: "Open Incidents",
      value: analytics?.openIncidents ?? 0,
      icon: AlertCircle,
      color: "orange",
    },
    {
      label: "Critical Incidents",
      value: analytics?.criticalIncidents ?? 0,
      icon: AlertTriangle,
      color: "red",
    },
    {
      label: "Resolved Incidents",
      value: analytics?.resolvedIncidents ?? 0,
      icon: CheckCircle2,
      color: "green",
    },
  ];

  const getSeverityClass = (severity) => (severity || "LOW").toLowerCase();
  const getStatusClass = (status) =>
    (status || "OPEN").toLowerCase().replace("_", "-");

  const renderIncidentTable = (items, showActions = false) => (
    <div className="table-wrapper">
      <table>
        <thead>
          <tr>
            <th>INCIDENT</th>
            <th>SERVICE</th>
            <th>SEVERITY</th>
            <th>STATUS</th>
            <th>CREATED</th>
            {showActions && <th>ACTIONS</th>}
          </tr>
        </thead>

        <tbody>
          {incidentsLoading ? (
            <tr>
              <td colSpan={showActions ? 6 : 5}>Loading incidents...</td>
            </tr>
          ) : items.length === 0 ? (
            <tr>
              <td colSpan={showActions ? 6 : 5}>No incidents found.</td>
            </tr>
          ) : (
            items.map((incident) => (
              <tr key={incident.id}>
                <td>
                  <button
                    className="incident-link"
                    onClick={() => handleViewIncident(incident.id)}
                  >
                    {incident.title}
                  </button>
                  <small>INC-{incident.id}</small>
                </td>

                <td>{incident.affectedService}</td>

                <td>
                  <span
                    className={`badge ${getSeverityClass(incident.severity)}`}
                  >
                    {incident.severity}
                  </span>
                </td>

                <td>
                  <span className={`status ${getStatusClass(incident.status)}`}>
                    {incident.status}
                  </span>
                </td>

                <td>
                  {incident.createdAt
                    ? new Date(incident.createdAt).toLocaleString()
                    : "—"}
                </td>

                {showActions && (
                  <td>
                    <div className="table-actions">
                      <button
                        type="button"
                        title="Edit incident"
                        aria-label={`Edit incident ${incident.title}`}
                        onClick={() => openEditForm(incident)}
                      >
                        <Pencil size={15} />
                      </button>

                      <button
                        type="button"
                        title="Delete incident"
                        aria-label={`Delete incident ${incident.title}`}
                        className="delete-action"
                        onClick={() => handleDeleteIncident(incident)}
                      >
                        <Trash2 size={15} />
                      </button>
                    </div>
                  </td>
                )}
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );

  const renderIncidentForm = () => (
    <section className="panel incident-form-panel">
      <div className="panel-header">
        <div>
          <h3>{editingIncident ? "Edit Incident" : "Create New Incident"}</h3>
          <p>
            {editingIncident
              ? `Update incident INC-${editingIncident.id}.`
              : "Report an infrastructure issue."}
          </p>
        </div>

        <button
          type="button"
          className="text-button"
          aria-label="Close incident form"
          onClick={() => setShowIncidentForm(false)}
        >
          <X size={17} />
        </button>
      </div>

      <form onSubmit={handleFormSubmit} className="incident-form">
        <label htmlFor="incident-title">Incident Title</label>
        <input
          id="incident-title"
          value={formData.title}
          onChange={(e) => setFormData({ ...formData, title: e.target.value })}
          maxLength={150}
          required
        />

        <label htmlFor="incident-description">Description</label>
        <textarea
          id="incident-description"
          value={formData.description}
          onChange={(e) =>
            setFormData({ ...formData, description: e.target.value })
          }
          maxLength={2000}
          required
        />

        <label htmlFor="incident-service">Affected Service</label>
        <input
          id="incident-service"
          value={formData.affectedService}
          onChange={(e) =>
            setFormData({ ...formData, affectedService: e.target.value })
          }
          required
        />

        <label htmlFor="incident-severity">Severity</label>
        <select
          id="incident-severity"
          value={formData.severity}
          onChange={(e) => setFormData({ ...formData, severity: e.target.value })}
        >
          <option value="LOW">Low</option>
          <option value="MEDIUM">Medium</option>
          <option value="HIGH">High</option>
          <option value="CRITICAL">Critical</option>
        </select>

        {editingIncident && (
          <>
            <label htmlFor="incident-status">Status</label>
            <select
              id="incident-status"
              value={formData.status}
              onChange={(e) =>
                setFormData({ ...formData, status: e.target.value })
              }
            >
              <option value="OPEN">OPEN</option>
              <option value="IN_PROGRESS">IN_PROGRESS</option>
              <option value="RESOLVED">RESOLVED</option>
            </select>
          </>
        )}

        {formError && <p className="form-error">{formError}</p>}

        <button type="submit" className="primary-button" disabled={submitting}>
          {submitting
            ? "Saving..."
            : editingIncident
              ? "Save Changes"
              : "Submit Incident"}
        </button>
      </form>
    </section>
  );

  const renderIncidentDetails = () => {
    if (detailsLoading) {
      return <section className="panel">Loading incident details...</section>;
    }

    if (!selectedIncident) return null;

    return (
      <section className="panel incident-form-panel">
        <div className="panel-header">
          <div>
            <h3>Incident Details — INC-{selectedIncident.id}</h3>
            <p>{selectedIncident.title}</p>
          </div>

          <button
            type="button"
            className="text-button"
            aria-label="Close incident details"
            onClick={() => setSelectedIncident(null)}
          >
            <X size={17} />
          </button>
        </div>

        <div className="details-grid">
          <div>
            <small>Description</small>
            <p>{selectedIncident.description}</p>
          </div>
          <div>
            <small>Affected Service</small>
            <p>{selectedIncident.affectedService}</p>
          </div>
          <div>
            <small>Severity</small>
            <p>
              <span
                className={`badge ${getSeverityClass(selectedIncident.severity)}`}
              >
                {selectedIncident.severity}
              </span>
            </p>
          </div>
          <div>
            <small>Status</small>
            <select
              aria-label="Incident status"
              value={selectedIncident.status}
              onChange={(e) => handleStatusUpdate(e.target.value)}
            >
              <option value="OPEN">OPEN</option>
              <option value="IN_PROGRESS">IN_PROGRESS</option>
              <option value="RESOLVED">RESOLVED</option>
            </select>
          </div>
          <div>
            <small>Created</small>
            <p>
              {selectedIncident.createdAt
                ? new Date(selectedIncident.createdAt).toLocaleString()
                : "—"}
            </p>
          </div>
        </div>

        <div className="details-actions">
          <button
            type="button"
            className="primary-button"
            onClick={() => openEditForm(selectedIncident)}
          >
            <Pencil size={15} /> Edit Incident
          </button>

          <button
            type="button"
            className="danger-button"
            onClick={() => handleDeleteIncident(selectedIncident)}
          >
            <Trash2 size={15} /> Delete Incident
          </button>
        </div>
      </section>
    );
  };

  const renderOverview = () => (
    <>
      <section className="welcome-section">
        <div>
          <h2>Infrastructure Overview 👋</h2>
          <p>Here&apos;s what&apos;s happening across your infrastructure.</p>
        </div>

        <button className="primary-button" onClick={openCreateForm}>
          <Plus size={16} /> Create Incident
        </button>
      </section>

      <section className="stats-grid">
        {stats.map((stat) => {
          const Icon = stat.icon;

          return (
            <div className="stat-card" key={stat.label}>
              <div className={`stat-icon ${stat.color}`}>
                <Icon size={21} />
              </div>
              <p>{stat.label}</p>
              <h2>{loading ? "..." : stat.value}</h2>
              <small>Live incident data</small>
            </div>
          );
        })}
      </section>

      <section className="content-grid">
        <div className="panel">
          <div className="panel-header">
            <div>
              <h3>Recent Incidents</h3>
              <p>Latest reported incidents.</p>
            </div>
            <button
              className="text-button"
              onClick={() => setActivePage("Incidents")}
            >
              View all →
            </button>
          </div>

          {renderIncidentTable(incidents.slice(0, 5))}
        </div>

        <div className="panel">
          <div className="panel-header">
            <div>
              <h3>Service Health</h3>
              <p>Incident-derived service overview.</p>
            </div>
          </div>

          {serviceInventory.map((service) => (
            <div className="service-row" key={service.name}>
              <div>
                <strong>{service.name}</strong>
                <small>{service.activeIncidents} active incidents</small>
              </div>
              <span
                className={
                  service.status === "Operational" ? "operational" : "degraded"
                }
              >
                {service.status}
              </span>
            </div>
          ))}

          <button
            className="text-button"
            onClick={() => setActivePage("Services")}
          >
            View services →
          </button>
        </div>
      </section>
    </>
  );

  const renderIncidentsPage = () => (
    <>
      <section className="welcome-section">
        <div>
          <h2>Incident Management</h2>
          <p>Create, search, update and manage incidents.</p>
        </div>

        <button className="primary-button" onClick={openCreateForm}>
          <Plus size={16} /> Create Incident
        </button>
      </section>

      <section className="panel">
        <div className="filter-toolbar">
          <div className="search-box">
            <Search size={17} />
            <input
              aria-label="Search incidents"
              placeholder="Search incidents..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
            />
          </div>

          <select
            aria-label="Filter incidents by severity"
            value={severityFilter}
            onChange={(e) => setSeverityFilter(e.target.value)}
          >
            <option value="ALL">All Severities</option>
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
            <option value="CRITICAL">Critical</option>
          </select>

          <button
            className="secondary-button"
            onClick={handleRefresh}
            disabled={incidentsLoading}
          >
            <RefreshCw size={15} /> Refresh
          </button>
        </div>

        <div className="panel-header">
          <div>
            <h3>All Incidents ({filteredIncidents.length})</h3>
            <p>Manage all reported incidents.</p>
          </div>
        </div>

        {renderIncidentTable(filteredIncidents, true)}
      </section>
    </>
  );

  const renderServicesPage = () => (
    <>
      <section className="welcome-section">
        <div>
          <h2>Service Inventory</h2>
          <p>Service status inferred from recorded incidents.</p>
        </div>

        <button
          className="secondary-button"
          onClick={handleRefresh}
          disabled={incidentsLoading}
        >
          <RefreshCw size={15} /> Refresh
        </button>
      </section>

      <section className="stats-grid">
        <div className="stat-card">
          <div className="stat-icon blue">
            <Server size={21} />
          </div>
          <p>Monitored Services</p>
          <h2>{serviceInventory.length}</h2>
          <small>Configured service inventory</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon green">
            <CheckCircle2 size={21} />
          </div>
          <p>Operational</p>
          <h2>
            {serviceInventory.filter((service) => service.status === "Operational")
              .length}
          </h2>
          <small>No active high/critical incidents</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon orange">
            <AlertTriangle size={21} />
          </div>
          <p>Degraded</p>
          <h2>
            {serviceInventory.filter((service) => service.status === "Degraded")
              .length}
          </h2>
          <small>Active high/critical incidents</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon red">
            <AlertCircle size={21} />
          </div>
          <p>Active Incidents</p>
          <h2>
            {incidents.filter((incident) => incident.status !== "RESOLVED")
              .length}
          </h2>
          <small>Across all recorded services</small>
        </div>
      </section>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h3>Services</h3>
            <p>Incident-based operational overview.</p>
          </div>
        </div>

        <div className="service-inventory">
          {serviceInventory.map((service) => (
            <div className="service-card" key={service.name}>
              <div className="service-card-heading">
                <div className="stat-icon blue">
                  <Server size={20} />
                </div>

                <span
                  className={
                    service.status === "Operational" ? "operational" : "degraded"
                  }
                >
                  <span className="status-dot" />
                  {service.status}
                </span>
              </div>

              <h3>{service.name}</h3>

              <div className="service-metrics">
                <div>
                  <small>Total incidents</small>
                  <strong>{service.totalIncidents}</strong>
                </div>
                <div>
                  <small>Active incidents</small>
                  <strong>{service.activeIncidents}</strong>
                </div>
              </div>

              <button
                className="text-button"
                onClick={() => {
                  setActivePage("Incidents");
                  setSearchTerm(service.name);
                  setSeverityFilter("ALL");
                }}
              >
                View related incidents →
              </button>
            </div>
          ))}
        </div>
      </section>
    </>
  );

  return (
    <div className="app-container">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">
            <Activity size={22} />
          </div>
          <span>
            PulseOps <b>AI</b>
          </span>
        </div>

        <div className="sidebar-label">WORKSPACE</div>

        <nav>
          {[
            { name: "Overview", icon: LayoutDashboard },
            { name: "Incidents", icon: ShieldAlert },
            { name: "Services", icon: Server },
          ].map(({ name, icon: Icon }) => (
            <button
              type="button"
              key={name}
              className={`nav-item ${activePage === name ? "active" : ""}`}
              onClick={() => setActivePage(name)}
            >
              <Icon size={19} />
              {name}
            </button>
          ))}
        </nav>

        <div className="sidebar-bottom">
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
              <span className="status-dot" />
              API Connected
            </span>
          </div>
        </header>

        {pageError && <p className="form-error">{pageError}</p>}
        {actionError && <p className="form-error">{actionError}</p>}

        {showIncidentForm && renderIncidentForm()}
        {renderIncidentDetails()}

        {activePage === "Overview" && renderOverview()}
        {activePage === "Incidents" && renderIncidentsPage()}
        {activePage === "Services" && renderServicesPage()}

        <footer>
          <span>PulseOps AI · Incident Intelligence Platform</span>
          <span>Dashboard · v1.1</span>
        </footer>
      </main>
    </div>
  );
}

export default App;
