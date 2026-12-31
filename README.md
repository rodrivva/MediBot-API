<div align="center">

# MediBot API

**Automated pharmacy dispensing REST API & interactive web panel built with Java 26 and Spring Boot 4.**

[🇬🇧 English](./README.md) · [🇪🇸 Leer en Español](./README.es.md) · [🚀 Live Demo](https://www.rodrigodiazq.com/medibot/)

</div>

---

## Overview

**MediBot API** is the web-native evolution of [Trabajo-farmacia](https://github.com/rodrivva/Trabajo-farmacia) (a university Java desktop application) into a layered client-server architecture.

It simulates an automated pharmacy robot with **4 dispensers** (each a **6×6** grid, **144 units** total capacity) that handles **FIFO dispensing with gravity compaction**, manufacturer filtering, per-column and full restocking, and a complete dispensing history—with **isolated per-visitor state** backed by an in-memory H2 database keyed by `HttpSession`.

- **Live Demo**: [www.rodrigodiazq.com/medibot/](https://www.rodrigodiazq.com/medibot/)
- **Author**: [Rodrigo Díaz Quintanar](https://www.rodrigodiazq.com/)

---

## Architecture

In production, static UI assets are served from the edge via **Cloudflare Workers** under `www.rodrigodiazq.com/medibot/`, while API traffic is proxied over HTTPS to the containerized **Spring Boot 4** backend on **Azure Container Apps** (scale-to-zero, single replica for session affinity).

```mermaid
flowchart LR
    U["Visitor"] --> CF["Cloudflare Worker<br/>www.rodrigodiazq.com/medibot/"]
    CF -- "HTML / CSS / JS / Logo" --> SA["Workers Static Assets<br/>(Edge)"]
    CF -- "/medibot/api/medibot/*<br/>(X-Origin-Verify + JSESSIONID)" --> AZ["Azure Container Apps<br/>Java 26 · Spring Boot 4 · H2"]
    GH["GitHub Actions (master)"] -- "OIDC + Docker Hub" --> AZ
```

### Key Technical Highlights

- **Layered Spring Boot 4 architecture**: `Controller` → `Service` → `Repository`, Java `record` DTOs, Jakarta Bean Validation, and centralized error handling (`GlobalExceptionHandler`).
- **Session isolation & concurrency safety**: Each visitor gets an independent MediBot instance stored in H2 via `HttpSession`, synchronized per session ID and automatically cleaned up on session expiration (`MediBotSessionCleanupListener`).
- **FIFO gravity compaction**: Dispensing removes matching units from the bottom of each column (`row 0`) upward and compacts remaining boxes down to `0..k-1`.
- **Production hardening (`SPRING_PROFILES_ACTIVE=prod`)**:
  - H2 Console disabled (`spring.h2.console.enabled=false`).
  - `HttpOnly`, `Secure`, `SameSite=Lax` session cookies with `server.forward-headers-strategy=framework`.
  - Constant-time `X-Origin-Verify` header validation (`OriginVerifyFilter`) so the container only accepts requests proxied by Cloudflare (while keeping `GET /health` open for Azure probes without creating sessions).
  - Non-root multi-stage Docker image (`eclipse-temurin:26-jre`).
- **Passwordless CI/CD**: GitHub Actions runs `./gradlew test`, builds and pushes a `linux/amd64` Docker image to Docker Hub, and updates Azure Container Apps using **OIDC (User-Assigned Managed Identity)**.

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| **Backend** | Java 26, Spring Boot 4.1.0, Spring Web MVC, Spring Data JPA, Jakarta Validation, Lombok |
| **Database** | H2 (in-memory relational schema isolated per `HttpSession`) |
| **Frontend** | Vanilla HTML5, CSS3, ES Modules JS (dual `/` and `/medibot/` subpath support + cold-start retry UX) |
| **Build & Test** | Gradle (Kotlin DSL), JUnit 5, Spring MockMvc, AssertJ |
| **Container & Cloud** | Multi-stage Docker, Docker Hub, Azure Container Apps, Cloudflare Workers, GitHub Actions (OIDC) |

---

## API Endpoints

Base path: `/api/medibot` (proxied as `/medibot/api/medibot` in production). All endpoints maintain per-visitor state via the `JSESSIONID` cookie.

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/health` | Lightweight health check (`{"status":"UP"}`), does not create an `HttpSession` |
| `GET` | `/api/medibot/estado` | Session summary: stock, capacity, dispensed count, active catalog & manufacturers |
| `GET` | `/api/medibot/dispensadores` | Full 6×6 matrix state of all 4 dispensers |
| `GET` | `/api/medibot/dispensadores/{numero}` | State of a single dispenser (`1`–`4`) |
| `POST` | `/api/medibot/dispensar` | Dispense medication (FIFO + optional manufacturer filter) |
| `POST` | `/api/medibot/reponer` | Restock all 4 dispensers to 100% capacity |
| `POST` | `/api/medibot/reponer/{nombre}` | Restock 1 unit per column assigned to `{nombre}` |
| `GET` | `/api/medibot/dispensados` | Dispensing history for the current session (newest first) |
| `POST` | `/api/medibot/reset` | Reset session and generate a brand-new MediBot stock layout |

### Example: Dispense Request

```bash
curl -X POST http://localhost:8080/api/medibot/dispensar \
  -H "Content-Type: application/json" \
  -c cookies.txt -b cookies.txt \
  -d '{"nombre": "M05", "cantidad": 2, "fabricante": null}'
```

---

## Running Locally

### Option 1: Gradle (requires JDK 26)

```bash
./gradlew bootRun
```

Open [http://localhost:8080](http://localhost:8080) (H2 Console available locally at `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:medibotdb`, user `sa`, empty password).

### Option 2: Docker Compose

```bash
docker compose up --build
```

### Production Profile Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `PORT` | `8080` | HTTP port exposed by Spring Boot |
| `SPRING_PROFILES_ACTIVE` | *(default)* | Set to `prod` to disable H2 Console and enforce secure cookies |
| `MEDIBOT_ORIGIN_SECRET` | *(empty)* | When set in `prod`, requires a matching `X-Origin-Verify` header on all routes except `/health` |
| `JAVA_OPTS` | `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0` | JVM container memory flags |

---

## Testing

```bash
./gradlew test
```

The test suite covers:
- **Domain & service logic** (`FarmaciaServiceTest`): 4×6×6 initialization, FIFO extraction & gravity compaction, manufacturer filtering, restocking, session isolation, and reset.
- **HTTP API & validation** (`MedibotControllerTest`): full end-to-end session isolation, Bean Validation `400` responses, type mismatch `400`, and `404` dispenser errors.
- **Health & origin security** (`HealthAndOriginFilterTest`): sessionless `/health` probe and `X-Origin-Verify` enforcement (`403` vs `200`).

---

## Deployment Documentation

See [docs/cloudflare-portfolio-integration.md](./docs/cloudflare-portfolio-integration.md) for the Azure Container Apps provisioning commands, GitHub Actions OIDC setup, and Cloudflare Worker integration details.
