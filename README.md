# Observability Demo — Spring Boot Microservices with OpenTelemetry

A **cloud-agnostic** reference project demonstrating the three pillars of observability
(Logging, Distributed Tracing, and Performance Metrics) using:

| Concern | Technology |
|---------|-----------|
| Traces | OpenTelemetry → OTel Collector → **Grafana Tempo** |
| Metrics | Micrometer Prometheus → **Prometheus** → Grafana |
| Logs | Logstash JSON → Docker → Promtail → **Grafana Loki** |
| Visualization | **Grafana** (pre-provisioned dashboards) |

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Client / demo.sh                          │
└───────────────────────────┬─────────────────────────────────────┘
                            │ :8080
                     ┌──────▼──────┐
                     │   Gateway   │  (Spring Cloud Gateway)
                     │  :8080      │  ← logs every request
                     └──┬──┬──┬───┘
            /api/orders │  │  │ /api/users
         ┌──────────────┘  │  └──────────────────┐
         ▼                 │ /api/products        ▼
  ┌──────────────┐         ▼              ┌──────────────┐
  │ order-service│  ┌──────────────┐      │ user-service │
  │   :8081      │  │product-service      │   :8083      │
  │  simulates   │  │   :8082      │      │ gauge: active│
  │  50-300ms    │  │ counter:     │      │   sessions   │
  │  10% failure │  │ product.views│      └──────────────┘
  └──┬──┬──┬────┘  └──────────────┘
     │  │  │
     │  │  └──────────────────────────────┐
     │  └─── product-service              │
     └─────────────────────────┐          ▼
                               │ ┌────────────────────┐
                               │ │notification-service│
                               │ │      :8084         │
                               │ │ simulates 200ms    │
                               │ │ counter: notif.sent│
                               │ └────────────────────┘
                               │
                ┌──────────────▼──────────────┐
                │       OTel Collector         │
                │  grpc:4317  http:4318        │
                └─────┬────────┬──────────────┘
                      │traces  │metrics
              ┌───────▼──┐  ┌──▼────────┐
              │  Tempo   │  │Prometheus │
              │  :3200   │  │  :9090    │
              └──────────┘  └───────────┘

  Docker logs → Promtail → Loki :3100

  Grafana :3000  ←── reads all three data sources
```

---

## Prerequisites

| Tool | Version |
|------|---------|
| Docker | ≥ 24.x |
| Docker Compose | ≥ 2.x |
| `curl` + `python3` | For `demo.sh` |

> ⚠️ **macOS / Docker Desktop**: Promtail mounts `/var/lib/docker/containers` from
> the VM, not the host. You may see Promtail fail with a "path not found" error.
> This only affects log collection — traces and metrics still work.
> To fix, either enable "Access to /var/lib/docker/containers" in Docker Desktop
> settings, or skip Promtail by commenting it out in `docker-compose.yml`.

---

## Quick Start

```bash
cd observability-demo

# Build all images and start all services (takes ~3–5 min first run)
docker compose up --build

# In a second terminal, run the traffic generator:
chmod +x demo.sh
./demo.sh
```

---

## Service URLs

| Service | URL | Description |
|---------|-----|-------------|
| **Gateway** | http://localhost:8080 | API entrypoint |
| **Order Service** | http://localhost:8081 | Direct access |
| **Product Service** | http://localhost:8082 | Direct access |
| **User Service** | http://localhost:8083 | Direct access |
| **Notification Service** | http://localhost:8084 | Direct access |
| **Grafana** | http://localhost:3000 | `admin / admin` |
| **Prometheus** | http://localhost:9090 | Metrics |
| **Loki** | http://localhost:3100 | Logs API |
| **Tempo** | http://localhost:3200 | Traces API |
| **OTel Collector** | http://localhost:4317/4318 | OTLP receiver |

---

## API Reference

### Orders (via gateway or direct)

```bash
# List all orders
curl http://localhost:8080/api/orders

# Get single order
curl http://localhost:8080/api/orders/order-001

# Create an order (may trigger 10% simulated failure)
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -d '{"userId":"user-1","productId":"prod-2","quantity":2}'
```

### Products

```bash
curl http://localhost:8080/api/products
curl http://localhost:8080/api/products/prod-1
```

### Users

```bash
curl http://localhost:8080/api/users/user-1
```

---

## Running the Demo Script

```bash
./demo.sh
```

The script:
1. Waits until the gateway is healthy
2. Posts **20 random orders** (expect ~2 simulated failures)
3. Fetches **10 random products** (increments `product.views.total` counter)
4. Fetches **5 user profiles**

---

## Exploring Observability in Grafana

Open **http://localhost:3000** (admin/admin)

### 📊 Pre-built Dashboard

Navigate to **Dashboards → Observability → Observability Demo**.

| Panel | Shows |
|-------|-------|
| HTTP Request Rate | `rate(http_server_requests_seconds_count[1m])` per service |
| P99 Latency | `histogram_quantile(0.99, ...)` — should spike on POST /orders |
| JVM Heap Usage | Heap used vs max per service |
| Error Rate (5xx) | ~10% on order-service due to simulation |
| Active Sessions | Gauge oscillating 50–200 from user-service |
| Product Views | Counter tagged by productId |
| Notifications Sent | Counter tagged by type |
| Log Stream | JSON logs from all services, filterable by service/traceId |
| Trace Search | Waterfall spans across all 4 services |

### 🔍 Trace Exploration

1. Go to **Explore → Tempo**
2. Query: `{resource.service.name="order-service"}`
3. Click a trace → see the full waterfall: gateway → order → product + user + notification
4. Click a span's **Log** link to jump to correlated Loki logs

### 📋 Log Exploration

1. Go to **Explore → Loki**
2. Query: `{service="order-service"} |= "orderId"`
3. Click a log line → copy `traceId` → paste into Tempo to see the full trace

### Useful PromQL Queries

```promql
# Request rate by service
rate(http_server_requests_seconds_count[1m])

# P99 latency (order-service has 50-300ms range)
histogram_quantile(0.99,
  rate(http_server_requests_seconds_bucket{job="order-service"}[5m]))

# 5xx error rate
sum(rate(http_server_requests_seconds_count{outcome="SERVER_ERROR"}[1m])) by (job)

# Product views by productId
increase(product_views_total[5m])

# Notification counter by type
notifications_sent_total

# JVM heap usage
jvm_memory_used_bytes{area="heap"}
```

---

## What Each Service Demonstrates

### gateway-service (port 8080)
- Spring Cloud Gateway routes `/api/**` to downstream services
- `RequestLoggingFilter` logs every request with method, path, status, duration, and traceId
- All requests automatically get a W3C `traceparent` header injected

### order-service (port 8081)
- Orchestrates calls to product, user, and notification services
- **Latency simulation**: random 50–300ms on POST /orders
- **Failure simulation**: 10% random `RuntimeException`
- Full error stack trace logged with context

### product-service (port 8082)
- Custom `Counter`: `product.views.total` tagged by `productId`
- Custom `Timer`: `product.lookup.duration`

### user-service (port 8083)
- Custom `Gauge`: `active.sessions` (refreshed every 5s, random 50–200)
- Scheduled updates visible as a live metric in Grafana

### notification-service (port 8084)
- Simulates email sending with 200ms delay
- Custom `Counter`: `notifications.sent.total` tagged by `type`

---

## Project Structure

```
observability-demo/
├── docker-compose.yml          # All services + observability stack
├── otel-collector-config.yml   # OTLP receiver → Tempo + Prometheus
├── prometheus.yml              # Scrape config for all services
├── loki-config.yml             # Loki single-binary filesystem mode
├── tempo-config.yml            # Tempo local storage + OTLP receiver
├── promtail-config.yml         # Docker log scraping → Loki
├── demo.sh                     # Traffic generator script
├── grafana/
│   └── provisioning/
│       ├── datasources/        # Auto-provisioned Prometheus/Loki/Tempo
│       └── dashboards/         # Pre-built observability dashboard
├── gateway-service/            # Spring Cloud Gateway
├── order-service/              # Order orchestration service
├── product-service/            # Product catalog service
├── user-service/               # User profile service
└── notification-service/       # Notification delivery service
```

---

## Technology Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.2.5 |
| Gateway | Spring Cloud Gateway 2023.0.1 |
| Tracing | Micrometer Tracing + OTel Bridge |
| Metrics | Micrometer + Prometheus Registry |
| Logging | Logback + Logstash JSON Encoder 7.4 |
| Container | eclipse-temurin:17-jre-alpine |
| Collector | OpenTelemetry Collector Contrib 0.96 |
| Trace Store | Grafana Tempo 2.4 |
| Log Store | Grafana Loki 2.9 |
| Metrics Store | Prometheus 2.50 |
| Visualization | Grafana 10.3 |

---

## Cleanup

```bash
docker compose down -v   # stop containers and remove volumes
```

