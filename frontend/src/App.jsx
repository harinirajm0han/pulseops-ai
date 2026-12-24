import { useCallback, useEffect, useMemo, useState } from "react";
import {
  getIncidentAnalytics,
  getAllIncidents,
  createIncident,
  getIncidentById,
  getIncidentAnalysis,
  updateIncident,
  deleteIncident,
  getAllServices,
  createMonitoredService,
  triggerHealthCheck,
  getServiceHistory,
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
  FileText,
} from "lucide-react";
import "./App.css";
import { useAuth } from "./auth/AuthContext";
import AuthScreen from "./components/AuthScreen";
import LogExplorer from "./components/LogExplorer";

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
  const { user, logout, loading: authLoading, isAdmin } = useAuth();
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
  const [incidentAnalysis, setIncidentAnalysis] = useState(null);
  const [analysisLoading, setAnalysisLoading] = useState(false);
  const [analysisError, setAnalysisError] = useState("");

  const [searchTerm, setSearchTerm] = useState("");
  const [severityFilter, setSeverityFilter] = useState("ALL");

  const [services, setServices] = useState([]);
  const [serviceLoading, setServiceLoading] = useState(false);
  const [serviceError, setServiceError] = useState("");
  const [apiConnected, setApiConnected] = useState(null);
  const [newService, setNewService] = useState({
    name: "",
    url: "",
    thresholdMs: 1000,
  });
  const [serviceSubmitting, setServiceSubmitting] = useState(false);
  const [checkingServiceId, setCheckingServiceId] = useState(null);
  const [serviceHistory, setServiceHistory] = useState({});
  const [historyLoadingId, setHistoryLoadingId] = useState(null);
  const [expandedHistoryId, setExpandedHistoryId] = useState(null);

  const refreshServices = useCallback(async () => {
    setServiceLoading(true);
    setServiceError("");

    try {
      const data = await getAllServices();
      setServices(data);
    } catch (err) {
      console.error("Service list loading failed:", err);
      setServiceError(
        err.response?.data?.message ||
          "Unable to load monitored services.",
      );
    } finally {
      setServiceLoading(false);
    }
  }, []);

  const refreshData = useCallback(async () => {
    try {
      const [incidentData, analyticsData] = await Promise.all([
        getAllIncidents(),
        getIncidentAnalytics(),
      ]);

      setIncidents(incidentData);
      setAnalytics(analyticsData);
      setPageError("");
      setApiConnected(true);
    } catch (err) {
      setApiConnected(false);
      throw err;
    }

    await refreshServices();
  }, [refreshServices]);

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

  const handleAddService = async (event) => {
    event.preventDefault();
    setServiceSubmitting(true);
    setServiceError("");

    try {
      await createMonitoredService({
        ...newService,
        thresholdMs: Number(newService.thresholdMs),
      });

      setNewService({ name: "", url: "", thresholdMs: 1000 });
      await refreshServices();
    } catch (err) {
      console.error("Service registration failed:", err);
      setServiceError(
        err.response?.data?.message || "Unable to register service.",
      );
    } finally {
      setServiceSubmitting(false);
    }
  };

  const loadServiceHistory = async (id) => {
    setHistoryLoadingId(id);
    setServiceError("");

    try {
      const history = await getServiceHistory(id);
      setServiceHistory((current) => ({ ...current, [id]: history }));
    } catch (err) {
      console.error("Service health history loading failed:", err);
      setServiceError("Unable to load service health history.");
    } finally {
      setHistoryLoadingId(null);
    }
  };

  const handleManualHealthCheck = async (id) => {
    setCheckingServiceId(id);
    setServiceError("");

    try {
      await triggerHealthCheck(id);
      await refreshServices();
      if (expandedHistoryId === id) {
        await loadServiceHistory(id);
      }
    } catch (err) {
      console.error("Manual service health check failed:", err);
      setServiceError("Health check failed.");
    } finally {
      setCheckingServiceId(null);
    }
  };

  const toggleServiceHistory = async (id) => {
    if (expandedHistoryId === id) {
      setExpandedHistoryId(null);
      return;
    }

    setExpandedHistoryId(id);
    await loadServiceHistory(id);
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
    setIncidentAnalysis(null);
    setAnalysisError("");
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
        setIncidentAnalysis(null);
        setAnalysisError("");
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

                      {isAdmin && (
                        <button
                          type="button"
                          title="Delete incident"
                          aria-label={`Delete incident ${incident.title}`}
                          className="delete-action"
                          onClick={() => handleDeleteIncident(incident)}
                        >
                          <Trash2 size={15} />
                        </button>
                      )}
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

    const handleAnalyzeIncident = async () => {
      if (!selectedIncident) return;

      setAnalysisLoading(true);
      setAnalysisError("");
      setIncidentAnalysis(null);

      try {
        const result = await getIncidentAnalysis(selectedIncident.id);
        setIncidentAnalysis(result);
      } catch (err) {
        console.error("Incident analysis failed:", err);
        setAnalysisError(
          err.response?.data?.message ||
            "Unable to analyse this incident. Please try again.",
        );
      } finally {
        setAnalysisLoading(false);
      }
    };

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
            onClick={() => {
              setSelectedIncident(null);
              setIncidentAnalysis(null);
              setAnalysisError("");
            }}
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

        <section className="rca-panel" aria-labelledby="rca-heading">
          <div className="rca-header">
            <div>
              <h3 id="rca-heading">
                <span aria-hidden="true">✦</span> AI Root Cause Analysis
              </h3>
              <p>Analyse monitoring signals and identify probable causes.</p>
            </div>

            <button
              type="button"
              className="primary-button"
              onClick={handleAnalyzeIncident}
              disabled={analysisLoading}
            >
              {analysisLoading ? "Analysing..." : "Analyse Incident"}
            </button>
          </div>

          {analysisError && <p className="form-error">{analysisError}</p>}

          {analysisLoading && (
            <p className="rca-loading" role="status">
              Reviewing incident details and recent service health checks...
            </p>
          )}

          {incidentAnalysis && (
            <div className="rca-results">
              <div className="rca-result-heading">
                <div>
                  <small>PROBABLE ROOT CAUSE</small>
                  <h4>{incidentAnalysis.probableCause}</h4>
                </div>

                <span
                  className={`rca-confidence ${incidentAnalysis.confidence?.toLowerCase()}`}
                >
                  {incidentAnalysis.confidence} CONFIDENCE
                </span>
              </div>

              <div className="rca-summary">
                <p>{incidentAnalysis.summary}</p>
                <small>
                  Current monitored status:{" "}
                  <strong>{incidentAnalysis.serviceStatus}</strong>
                </small>
              </div>

              <div className="rca-columns">
                <div>
                  <h4>Evidence</h4>
                  <ul>
                    {incidentAnalysis.evidence?.map((item, index) => (
                      <li key={index}>{item}</li>
                    ))}
                  </ul>
                </div>

                <div>
                  <h4>Recommended Actions</h4>
                  <ul>
                    {incidentAnalysis.recommendations?.map((item, index) => (
                      <li key={index}>{item}</li>
                    ))}
                  </ul>
                </div>
              </div>

              <small className="rca-disclaimer">
                This is an evidence-based probable-cause assessment, not a confirmed
                diagnosis. Correlation does not establish causation.
              </small>

              <small className="rca-timestamp">
                Analysed:{" "}
                {incidentAnalysis.analyzedAt
                  ? new Date(incidentAnalysis.analyzedAt).toLocaleString()
                  : "—"}
              </small>
            </div>
          )}
        </section>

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
              <h3>Incident activity by service</h3>
              <p>Incident-derived overview; live monitoring is on Services.</p>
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
          <h2>Service Monitoring</h2>
          <p>Live health checks and service availability.</p>
        </div>

        <button
          className="secondary-button"
          onClick={refreshServices}
          disabled={serviceLoading}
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
          <h2>{services.length}</h2>
          <small>Registered health-check targets</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon green">
            <CheckCircle2 size={21} />
          </div>
          <p>Healthy</p>
          <h2>
            {services.filter((service) => service.status === "HEALTHY")
              .length}
          </h2>
          <small>Within configured response threshold</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon orange">
            <AlertTriangle size={21} />
          </div>
          <p>Degraded</p>
          <h2>
            {services.filter((service) => service.status === "DEGRADED")
              .length}
          </h2>
          <small>Non-2xx response or slow response</small>
        </div>

        <div className="stat-card">
          <div className="stat-icon red">
            <AlertCircle size={21} />
          </div>
          <p>Down / Unknown</p>
          <h2>
            {
              services.filter(
                (service) =>
                  service.status === "DOWN" || service.status === "UNKNOWN",
              ).length
            }
          </h2>
          <small>Unreachable or not yet checked</small>
        </div>
      </section>

      <section className="panel service-monitoring-panel">
        <div className="panel-header">
          <div>
            <h3>Register a Service</h3>
            <p>
              Only destinations on the backend administrator&apos;s approved
              hostname allowlist can be monitored.
            </p>
          </div>
        </div>

        <form className="service-registration-form" onSubmit={handleAddService}>
          <label htmlFor="monitored-service-name">Service name</label>
          <input
            id="monitored-service-name"
            value={newService.name}
            onChange={(e) =>
              setNewService({ ...newService, name: e.target.value })
            }
            maxLength={100}
            required
          />

          <label htmlFor="monitored-service-url">Health check URL</label>
          <input
            id="monitored-service-url"
            type="url"
            value={newService.url}
            onChange={(e) =>
              setNewService({ ...newService, url: e.target.value })
            }
            maxLength={2048}
            placeholder="https://approved-host.example/health"
            required
          />

          <label htmlFor="monitored-service-threshold">
            Response threshold (ms)
          </label>
          <input
            id="monitored-service-threshold"
            type="number"
            min="1"
            max="60000"
            value={newService.thresholdMs}
            onChange={(e) =>
              setNewService({
                ...newService,
                thresholdMs: e.target.value,
              })
            }
            required
          />

          <button
            type="submit"
            className="primary-button"
            disabled={serviceSubmitting}
          >
            {serviceSubmitting ? "Registering..." : "Add Service"}
          </button>
        </form>

        {serviceError && (
          <p className="error-message" role="alert">
            {serviceError}
          </p>
        )}

        <div className="panel-header service-list-heading">
          <div>
            <h3>Monitored Services</h3>
            <p>Health checks run on the configured schedule.</p>
          </div>
        </div>

        {serviceLoading ? (
          <p>Loading monitored services...</p>
        ) : services.length === 0 ? (
          <p>No monitored services are registered.</p>
        ) : (
          <div className="service-grid">
            {services.map((service) => {
              const status = service.status || "UNKNOWN";
              const history = serviceHistory[service.id] || [];

              return (
                <article className="service-card" key={service.id}>
                  <div className="service-card-heading">
                    <h3>{service.name}</h3>
                    <span
                      className={`status-badge ${status.toLowerCase()}`}
                    >
                      {status}
                    </span>
                  </div>

                  <p className="service-url">{service.url}</p>
                  <p>
                    Response time: {service.responseTimeMs ?? "—"}
                    {service.responseTimeMs != null ? " ms" : ""}
                  </p>
                  <p>HTTP status: {service.httpStatus ?? "—"}</p>
                  <p>{service.message}</p>
                  <p>
                    Threshold: {service.thresholdMs ?? "—"}
                    {service.thresholdMs != null ? " ms" : ""}
                  </p>
                  <p>
                    Last checked:{" "}
                    {service.lastCheckedAt
                      ? new Date(service.lastCheckedAt).toLocaleString()
                      : "Not checked yet"}
                  </p>

                  <div className="service-card-actions">
                    <button
                      type="button"
                      className="secondary-button"
                      onClick={() => handleManualHealthCheck(service.id)}
                      disabled={checkingServiceId === service.id}
                    >
                      <RefreshCw size={15} />
                      {checkingServiceId === service.id
                        ? "Checking..."
                        : "Check Now"}
                    </button>
                    <button
                      type="button"
                      className="text-button"
                      onClick={() => toggleServiceHistory(service.id)}
                    >
                      {expandedHistoryId === service.id
                        ? "Hide history"
                        : "Check history"}
                    </button>
                    <button
                      type="button"
                      className="text-button"
                      onClick={() => {
                        setActivePage("Incidents");
                        setSearchTerm(service.name);
                        setSeverityFilter("ALL");
                      }}
                    >
                      Related incidents
                    </button>
                  </div>

                  {expandedHistoryId === service.id && (
                    <div className="service-history">
                      <h4>Recent health checks</h4>
                      {historyLoadingId === service.id ? (
                        <p>Loading history...</p>
                      ) : history.length === 0 ? (
                        <p>No health checks recorded yet.</p>
                      ) : (
                        <ul>
                          {history.map((check) => (
                            <li key={check.id}>
                              <span
                                className={`status-badge ${(check.status || "UNKNOWN").toLowerCase()}`}
                              >
                                {check.status}
                              </span>
                              <span>
                                {check.checkedAt
                                  ? new Date(check.checkedAt).toLocaleString()
                                  : "—"}
                              </span>
                              <span>
                                HTTP {check.httpStatus ?? "—"} ·{" "}
                                {check.responseTimeMs ?? "—"} ms
                              </span>
                              <small>{check.message}</small>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  )}
                </article>
              );
            })}
          </div>
        )}
      </section>
    </>
  );

  if (authLoading) {
    return <div className="auth-page">Loading PulseOps AI...</div>;
  }

  if (!user) {
    return <AuthScreen />;
  }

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
            { name: "Logs", icon: FileText },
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
            <div className="avatar">
              {user.username.slice(0, 2).toUpperCase()}
            </div>
            <div>
              <strong>{user.username}</strong>
              <small>{user.role}</small>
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
              <span
                className={`status-dot ${apiConnected === false ? "offline" : ""}`}
              />
              {apiConnected === null
                ? "Connecting..."
                : apiConnected
                  ? "API Connected"
                  : "API Disconnected"}
            </span>
            <button
              type="button"
              className="secondary-button"
              onClick={logout}
            >
              Logout
            </button>
          </div>
        </header>

        {pageError && <p className="form-error">{pageError}</p>}
        {actionError && <p className="form-error">{actionError}</p>}

        {showIncidentForm && renderIncidentForm()}
        {renderIncidentDetails()}

        {activePage === "Overview" && renderOverview()}
        {activePage === "Incidents" && renderIncidentsPage()}
        {activePage === "Services" && renderServicesPage()}
        {activePage === "Logs" && <LogExplorer />}

        <footer>
          <span>PulseOps AI · Incident Intelligence Platform</span>
          <span>Dashboard · v1.1</span>
        </footer>
      </main>
    </div>
  );
}

export default App;
