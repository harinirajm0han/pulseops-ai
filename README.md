# pulseops-ai
AI-powered incident management and root cause analysis platform

## Service monitoring

Service health checks are disabled until an operator configures
`PULSEOPS_MONITORING_ALLOWED_HOSTS` on the backend. Set it to a comma-separated
list of exact DNS hostnames, optionally with explicit ports (for example,
`api.example.test,internal-api.example.test:8080`). Only configure destinations
you own or are authorized to monitor. Redirects are not followed, request
timeouts are bounded, manual checks are rate-limited, the service count is
capped, and health-check history is retained for 30 days by default.

The service-management API does not provide authentication. Restrict backend
access to trusted operators and apply network egress controls before configuring
the allowlist. The default H2 database is in-memory, so registered services and
health history are lost when the backend restarts.

## Observability

PulseOps AI uses Prometheus and Grafana for application observability.

### Metrics

Spring Boot Actuator exposes:

- `/actuator/health`
- `/actuator/info`
- `/actuator/prometheus`

Custom application metrics:

- `pulseops_incidents`
- `pulseops_monitored_services`
- `pulseops_health_checks`

Standard Micrometer metrics include HTTP request statistics and JVM memory and
thread metrics.

### Monitoring stack

- Prometheus collects and scrapes metrics.
- Grafana provides dashboards and visualization.
- Dashboard provisioning: `monitoring/grafana`.
- Prometheus configuration: `monitoring/prometheus/prometheus.yml`.

Start the local development stack from `monitoring` with
`docker compose up -d`. Prometheus is available on port 9090 and Grafana on
port 3000 (`admin` / `pulseops-dev` by default). Set `GRAFANA_ADMIN_PASSWORD`
before startup to override the local default. These settings are for local
development only; restrict access, use managed credentials, and configure
authenticated access before using monitoring endpoints in production.
