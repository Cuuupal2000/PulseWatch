# PulseWatch — API & Website Uptime Monitor + Status Page

A full-stack observability & uptime monitoring platform inspired by BetterStack and UptimeRobot, built with **Java 21 + Spring Boot 3** and **React + Vite**.

## Key Features

- **Scheduled Background Health Checks:** Spring `@Scheduled` parallel HTTP pings every 30s measuring exact response latency (`ms`) and HTTP status codes.
- **Automatic Incident Detection & Recovery:** Automatically opens incidents on `UP → DEGRADED/DOWN` transitions and resolves them when services recover.
- **HMAC-SHA256 Signed Alert Webhooks:** Dispatches signed JSON webhook alerts (`X-PulseWatch-Signature`) on state changes and logs every delivery attempt.
- **Ops Dashboard & Public Status Page:**
  - Live `ONLINE` / `DEGRADED` / `DOWN` status cards with **30-segment interactive uptime bars**
  - Interactive SVG **Response-Time Latency Chart** with degraded-threshold line and hover tooltips
  - Incident History Feed, Webhook Delivery Log, and a clean customer-facing **Public Status Page** view

## Quick Start

### 1. Start the Backend (port `8082`)
```powershell
cd backend
mvn spring-boot:run
```

### 2. Start the Frontend (port `5175`)
```powershell
cd frontend
npm install
npm run dev
```
Open **`http://localhost:5175`** to view the Ops Dashboard and Public Status Page.
