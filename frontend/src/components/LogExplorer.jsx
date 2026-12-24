import { useEffect, useState } from "react";
import {
  getLogAnalytics,
  getLogAnomalies,
  getLogs,
  getLogPatterns,
  ingestLog,
} from "../services/incidentService";

const EMPTY_FORM = {
  serviceName: "Payment Service",
  level: "ERROR",
  message: "",
};

function getErrorMessage(error, fallback) {
  return (
    error.response?.data?.message ||
    error.response?.data?.detail ||
    fallback
  );
}

function LogExplorer() {
  const [logs, setLogs] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [patterns, setPatterns] = useState([]);
  const [anomalies, setAnomalies] = useState([]);
  const [filters, setFilters] = useState({ serviceName: "", level: "" });
  const [refreshKey, setRefreshKey] = useState(0);
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  useEffect(() => {
    let cancelled = false;

    const loadDashboard = async () => {
      try {
        const [logData, analyticsData, patternData, anomalyData] =
          await Promise.all([
            getLogs({ ...filters, page: 0, size: 100 }),
            getLogAnalytics(),
            getLogPatterns(),
            getLogAnomalies(),
          ]);
        if (cancelled) return;
        setError("");
        setLogs(logData);
        setAnalytics(analyticsData);
        setPatterns(patternData);
        setAnomalies(anomalyData);
      } catch (requestError) {
        if (!cancelled) {
          console.error("Log dashboard loading failed:", requestError);
          setError(getErrorMessage(requestError, "Unable to load log analytics."));
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    void loadDashboard();
    return () => {
      cancelled = true;
    };
  }, [filters, refreshKey]);

  const handleRefresh = () => {
    setLoading(true);
    setRefreshKey((key) => key + 1);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    setSuccess("");

    try {
      await ingestLog(form);
      setForm((current) => ({ ...current, message: "" }));
      setSuccess("Log ingested successfully.");
      setLoading(true);
      setRefreshKey((key) => key + 1);
    } catch (requestError) {
      console.error("Log ingestion failed:", requestError);
      setError(getErrorMessage(requestError, "Unable to ingest log."));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="log-explorer">
      <section className="welcome-section">
        <div>
          <h2>Log Intelligence</h2>
          <p>
            Ingest application logs, identify recurring errors and detect
            unusual error activity.
          </p>
        </div>
        <button
          className="secondary-button"
          type="button"
          onClick={handleRefresh}
          disabled={loading}
        >
          Refresh
        </button>
      </section>

      {error && (
        <p className="log-error" role="alert">
          {error}
        </p>
      )}
      {success && (
        <p className="log-success" role="status">
          {success}
        </p>
      )}

      <section className="stats-grid">
        <div className="stat-card">
          <div className="stat-icon blue">LOG</div>
          <p>Total Logs (24h)</p>
          <h2>{analytics?.totalLogs24h ?? "—"}</h2>
          <small>Ingested application events</small>
        </div>
        <div className="stat-card">
          <div className="stat-icon red">ERR</div>
          <p>Errors (24h)</p>
          <h2>{analytics?.errorCount24h ?? "—"}</h2>
          <small>ERROR severity logs</small>
        </div>
        <div className="stat-card">
          <div className="stat-icon orange">WRN</div>
          <p>Warnings (24h)</p>
          <h2>{analytics?.warningCount24h ?? "—"}</h2>
          <small>WARN severity logs</small>
        </div>
        <div className="stat-card">
          <div className="stat-icon green">PAT</div>
          <p>Unique Patterns</p>
          <h2>{analytics?.uniquePatterns24h ?? "—"}</h2>
          <small>Normalized message fingerprints</small>
        </div>
      </section>

      <section className="panel log-panel">
        <div className="panel-header">
          <div>
            <h3>Ingest Application Log</h3>
            <p>
              Submit a sample event. Do not include passwords, tokens, or
              customer data.
            </p>
          </div>
        </div>
        <form className="log-form" onSubmit={handleSubmit}>
          <label htmlFor="log-service">Service name</label>
          <input
            id="log-service"
            maxLength={100}
            value={form.serviceName}
            onChange={(event) =>
              setForm({ ...form, serviceName: event.target.value })
            }
            required
          />
          <label htmlFor="log-level">Severity</label>
          <select
            id="log-level"
            value={form.level}
            onChange={(event) => setForm({ ...form, level: event.target.value })}
          >
            <option value="ERROR">ERROR</option>
            <option value="WARN">WARN</option>
            <option value="INFO">INFO</option>
            <option value="DEBUG">DEBUG</option>
            <option value="TRACE">TRACE</option>
          </select>
          <label htmlFor="log-message">Log message</label>
          <textarea
            id="log-message"
            value={form.message}
            maxLength={4000}
            onChange={(event) => setForm({ ...form, message: event.target.value })}
            placeholder="Database connection timeout while processing payment."
            required
          />
          <button
            type="submit"
            className="primary-button"
            disabled={submitting}
          >
            {submitting ? "Ingesting..." : "Ingest Log"}
          </button>
        </form>
      </section>

      <section className="panel log-panel">
        <div className="panel-header">
          <div>
            <h3>Anomaly Detection</h3>
            <p>Error spikes compared with the preceding 60-minute baseline.</p>
          </div>
          <span className="log-count">{anomalies.length} detected</span>
        </div>
        {loading ? (
          <p>Analysing log activity...</p>
        ) : anomalies.length === 0 ? (
          <p className="empty-state">No error spikes detected.</p>
        ) : (
          <div className="anomaly-list">
            {anomalies.map((anomaly) => (
              <article
                className="anomaly-card"
                key={`${anomaly.serviceName}-${anomaly.type}`}
              >
                <div>
                  <strong>{anomaly.serviceName}</strong>
                  <span className="badge critical">{anomaly.type}</span>
                </div>
                <p>{anomaly.description}</p>
                <div className="anomaly-metrics">
                  <span>
                    Current errors:{" "}
                    <strong>{anomaly.currentErrorCount}</strong>
                  </span>
                  <span>
                    Baseline:{" "}
                    <strong>{anomaly.baselineAverage.toFixed(2)}</strong>
                  </span>
                  <span>
                    Spike ratio:{" "}
                    <strong>{anomaly.spikeRatio.toFixed(2)}x</strong>
                  </span>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>

      <section className="panel log-panel">
        <div className="panel-header">
          <div>
            <h3>Recurring Error Patterns</h3>
            <p>Repeated normalized ERROR and WARN messages.</p>
          </div>
        </div>
        {patterns.length === 0 ? (
          <p className="empty-state">No recurring patterns found.</p>
        ) : (
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>SERVICE</th>
                  <th>LEVEL</th>
                  <th>MESSAGE</th>
                  <th>OCCURRENCES</th>
                  <th>LAST SEEN</th>
                </tr>
              </thead>
              <tbody>
                {patterns.map((pattern) => (
                  <tr
                    key={`${pattern.serviceName}-${pattern.level}-${pattern.fingerprint}`}
                  >
                    <td>{pattern.serviceName}</td>
                    <td>
                      <span className={`log-level ${pattern.level.toLowerCase()}`}>
                        {pattern.level}
                      </span>
                    </td>
                    <td className="log-message-cell">{pattern.sampleMessage}</td>
                    <td>{pattern.occurrences}</td>
                    <td>
                      {pattern.lastSeen
                        ? new Date(pattern.lastSeen).toLocaleString()
                        : "—"}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="panel log-panel">
        <div className="panel-header">
          <div>
            <h3>Log Explorer</h3>
            <p>Search and filter recent application logs.</p>
          </div>
        </div>
        <div className="filter-toolbar">
          <input
            aria-label="Filter by service"
            placeholder="Filter by service..."
            value={filters.serviceName}
            onChange={(event) => {
              setLoading(true);
              setFilters({ ...filters, serviceName: event.target.value });
            }}
          />
          <select
            aria-label="Filter by log severity"
            value={filters.level}
            onChange={(event) => {
              setLoading(true);
              setFilters({ ...filters, level: event.target.value });
            }}
          >
            <option value="">All levels</option>
            <option value="ERROR">ERROR</option>
            <option value="WARN">WARN</option>
            <option value="INFO">INFO</option>
            <option value="DEBUG">DEBUG</option>
            <option value="TRACE">TRACE</option>
          </select>
        </div>
        {loading ? (
          <p>Loading logs...</p>
        ) : logs.length === 0 ? (
          <p className="empty-state">No logs match your filters.</p>
        ) : (
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>TIME</th>
                  <th>SERVICE</th>
                  <th>LEVEL</th>
                  <th>MESSAGE</th>
                </tr>
              </thead>
              <tbody>
                {logs.map((log) => (
                  <tr key={log.id}>
                    <td>
                      {log.occurredAt
                        ? new Date(log.occurredAt).toLocaleString()
                        : "—"}
                    </td>
                    <td>{log.serviceName}</td>
                    <td>
                      <span className={`log-level ${log.level.toLowerCase()}`}>
                        {log.level}
                      </span>
                    </td>
                    <td className="log-message-cell">{log.message}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

export default LogExplorer;
