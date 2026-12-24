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

The service-management API is protected by Spring Security and JWT authentication.
Restrict backend access with network controls and apply appropriate operator policy
before configuring the allowlist.

## Authentication and Authorization

PulseOps AI uses Spring Security and JWT-based authentication.

### Features

- User registration and login
- BCrypt password hashing
- JWT access tokens
- Token expiration
- PostgreSQL user persistence
- ADMIN and ENGINEER roles
- Protected incident and monitoring APIs
- Role-based incident deletion
- Authenticated React dashboard

### Authentication APIs

| Method | Endpoint | Access |
|---|---|---|
| POST | /api/auth/register | Public |
| POST | /api/auth/login | Public |
| GET | /api/auth/me | Authenticated |

### Authorization

- New accounts receive the ENGINEER role.
- ADMIN accounts must be promoted through an administrative database operation.
- Both roles can access incident and service monitoring features.
- Only ADMIN can delete incidents.

### Local configuration

Generate a JWT signing secret:

```sh
openssl rand -base64 32
```

Set `JWT_SECRET_BASE64` before starting the backend.

Never commit actual JWT secrets or passwords.

### Token handling

The React application stores the short-lived access token
in `sessionStorage` and sends it using the Authorization Bearer header.

For production, use secure HttpOnly refresh-token cookies,
refresh-token rotation, and additional security hardening.

## Log intelligence

Authenticated users can ingest and explore application logs through the
dashboard's **Logs** page. Logs are stored in PostgreSQL with normalized
fingerprints for recurring ERROR/WARN patterns. The analytics endpoints report
the preceding 24 hours; anomaly detection compares the latest 15 minutes with
the preceding 60-minute baseline and requires at least five current errors.
Incident correlation matches the affected service name and a window from 30
minutes before through two hours after incident creation.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/logs` | Ingest one log |
| POST | `/api/logs/batch` | Ingest up to 100 logs |
| GET | `/api/logs` | Search logs with optional service, level, page, and size filters |
| GET | `/api/logs/analytics` | 24-hour counts and anomaly total |
| GET | `/api/logs/patterns` | Top recurring ERROR/WARN patterns |
| GET | `/api/logs/anomalies` | Current error spikes |
| GET | `/api/logs/incidents/{id}` | Logs correlated to an incident |

When AI RCA is enabled, up to 20 correlated ERROR/WARN messages are included
as evidence for Gemini. Treat log messages as sensitive input: submit only
synthetic or appropriately redacted logs, never passwords, access tokens, or
customer data.

## PostgreSQL Persistence

PulseOps AI uses PostgreSQL for persistent storage of incidents, monitored
services and service health-check history.

### Prerequisites

- Docker
- Docker Compose
- Java and Maven

### Start PostgreSQL

From the project root:

```sh
docker compose up -d postgres
```

Check container health:

```sh
docker compose ps
```

View database logs:

```sh
docker compose logs -f postgres
```

### Start the Spring Boot backend

```sh
cd backend
./mvnw spring-boot:run
```

The backend connects to PostgreSQL using environment variables.

### Database configuration

| Variable    | Default               |
| ----------- | --------------------- |
| DB_HOST     | localhost             |
| DB_PORT     | 5432                  |
| DB_NAME     | pulseops              |
| DB_USERNAME | pulseops              |
| DB_PASSWORD | pulseops_dev_password |

Use secure credentials outside local development.

### Persistence

PostgreSQL data is stored in the Docker volume `pulseops-postgres-data`.
Restarting the PostgreSQL container does not remove the stored database.

To stop the database:

```sh
docker compose down
```

To permanently remove the local database and its stored data:

```sh
docker compose down -v
```

**Warning:** The second command deletes the PostgreSQL data volume.

### Automated testing

Backend tests use an isolated in-memory H2 database and do not require a
running PostgreSQL container.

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
