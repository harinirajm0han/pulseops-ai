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
