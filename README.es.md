<div align="center">

# MediBot API

**API REST de dispensación farmacéutica automatizada y panel web interactivo desarrollado con Java 26 y Spring Boot 4.**

[🇬🇧 Read in English](./README.md) · [🇪🇸 Español](./README.es.md) · [🚀 Demo en vivo](https://www.rodrigodiazq.com/medibot/)

</div>

---

## Descripción

**MediBot API** es la evolución web de [Trabajo-farmacia](https://github.com/rodrivva/Trabajo-farmacia) (proyecto universitario de escritorio en Java) hacia una arquitectura cliente-servidor por capas.

Simula un robot dispensador de farmacia compuesto por **4 dispensadores** (matriz **6×6** cada uno, **144 unidades** de capacidad total) con **dispensación FIFO con compactación por gravedad**, filtrado por farmacéutica, reposición individual o global e historial de dispensaciones, manteniendo un **estado aislado por visitante** en H2 en memoria asociado a su `HttpSession`.

- **Demo en vivo**: [www.rodrigodiazq.com/medibot/](https://www.rodrigodiazq.com/medibot/)
- **Autor**: [Rodrigo Díaz Quintanar](https://www.rodrigodiazq.com/)

---

## Arquitectura

En producción, los archivos estáticos de la UI se sirven desde el edge mediante **Cloudflare Workers** en `www.rodrigodiazq.com/medibot/`, mientras que las peticiones de API se proxean por HTTPS hacia el contenedor **Spring Boot 4** en **Azure Container Apps** (escala a cero sin tráfico y réplica única para garantizar afinidad de sesión).

```mermaid
flowchart LR
    U["Visitante"] --> CF["Cloudflare Worker<br/>www.rodrigodiazq.com/medibot/"]
    CF -- "HTML / CSS / JS / Logo" --> SA["Workers Static Assets<br/>(Edge)"]
    CF -- "/medibot/api/medibot/*<br/>(X-Origin-Verify + JSESSIONID)" --> AZ["Azure Container Apps<br/>Java 26 · Spring Boot 4 · H2"]
    GH["GitHub Actions (master)"] -- "OIDC + Docker Hub" --> AZ
```

### Aspectos Técnicos Destacados

- **Arquitectura Spring Boot 4 por capas**: `Controller` → `Service` → `Repository`, DTOs inmutables con Java `record`, validación con Jakarta Bean Validation y manejo centralizado de errores (`GlobalExceptionHandler`).
- **Aislamiento de sesión y concurrencia**: cada visitante dispone de su propio MediBot en H2 vinculado a `HttpSession`, sincronizado por sesión y limpiado automáticamente al expirar (`MediBotSessionCleanupListener`).
- **Compactación FIFO por gravedad**: al dispensar se extraen las unidades desde la base (`fila 0`) hacia arriba y el resto de cajas desciende automáticamente para ocupar `0..k-1`.
- **Endurecimiento en producción (`SPRING_PROFILES_ACTIVE=prod`)**:
  - Consola H2 deshabilitada (`spring.h2.console.enabled=false`).
  - Cookies de sesión `HttpOnly`, `Secure` y `SameSite=Lax` con `server.forward-headers-strategy=framework`.
  - Validación en tiempo constante de la cabecera `X-Origin-Verify` (`OriginVerifyFilter`) para aceptar únicamente tráfico procedente del Worker de Cloudflare (manteniendo `GET /health` accesible para sondas de Azure sin crear sesiones).
  - Imagen Docker multi-etapa con usuario no-root (`eclipse-temurin:26-jre`).
- **CI/CD sin contraseñas estáticas**: GitHub Actions ejecuta `./gradlew test`, construye y publica la imagen `linux/amd64` en Docker Hub y actualiza Azure Container Apps autenticándose por **OIDC (User-Assigned Managed Identity)**.

---

## Stack Tecnológico

| Capa | Tecnologías |
| --- | --- |
| **Backend** | Java 26, Spring Boot 4.1.0, Spring Web MVC, Spring Data JPA, Jakarta Validation, Lombok |
| **Base de datos** | H2 (esquema relacional en memoria aislado por `HttpSession`) |
| **Frontend** | HTML5, CSS3, JavaScript (compatible con `/` local y `/medibot/` en producción + gestión de cold start con reintentos) |
| **Build & Testing** | Gradle (Kotlin DSL), JUnit 5, Spring MockMvc, AssertJ |
| **Contenedor & Cloud** | Docker multi-etapa, Docker Hub, Azure Container Apps, Cloudflare Workers, GitHub Actions (OIDC) |

---

## Endpoints de la API

Ruta base: `/api/medibot` (proxeada como `/medibot/api/medibot` en producción). Todos los endpoints conservan el estado del visitante mediante la cookie `JSESSIONID`.

| Método | Endpoint | Descripción |
| --- | --- | --- |
| `GET` | `/health` | Comprobación ligera de estado (`{"status":"UP"}`), no crea `HttpSession` |
| `GET` | `/api/medibot/estado` | Resumen de sesión: stock actual, capacidad, dispensados, catálogo y fabricantes |
| `GET` | `/api/medibot/dispensadores` | Estado completo de las matrices 6×6 de los 4 dispensadores |
| `GET` | `/api/medibot/dispensadores/{numero}` | Estado de un dispensador concreto (`1`–`4`) |
| `POST` | `/api/medibot/dispensar` | Dispensar medicamento (FIFO + filtro opcional de farmacéutica) |
| `POST` | `/api/medibot/reponer` | Reponer los 4 dispensadores al 100% de capacidad |
| `POST` | `/api/medibot/reponer/{nombre}` | Reponer 1 unidad en cada columna asignada a `{nombre}` |
| `GET` | `/api/medibot/dispensados` | Historial de medicamentos dispensados en la sesión actual (más recientes primero) |
| `POST` | `/api/medibot/reset` | Reiniciar la sesión y generar un reparto nuevo de stock |

### Ejemplo: Petición de dispensación

```bash
curl -X POST http://localhost:8080/api/medibot/dispensar \
  -H "Content-Type: application/json" \
  -c cookies.txt -b cookies.txt \
  -d '{"nombre": "M05", "cantidad": 2, "fabricante": null}'
```

---

## Ejecución en Local

### Opción 1: Gradle (requiere JDK 26)

```bash
./gradlew bootRun
```

Abre [http://localhost:8080](http://localhost:8080) (la Consola H2 está disponible en local en `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:medibotdb`, usuario `sa`, contraseña vacía).

### Opción 2: Docker Compose

```bash
docker compose up --build
```

### Variables de Entorno (Perfil de Producción)

| Variable | Por defecto | Descripción |
| --- | --- | --- |
| `PORT` | `8080` | Puerto HTTP expuesto por Spring Boot |
| `SPRING_PROFILES_ACTIVE` | *(default)* | Usar `prod` para desactivar Consola H2 y activar cookies `Secure` |
| `MEDIBOT_ORIGIN_SECRET` | *(vacío)* | Si se define en `prod`, exige la cabecera `X-Origin-Verify` en todas las rutas excepto `/health` |
| `JAVA_OPTS` | `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0` | Flags de memoria JVM para contenedor |

---

## Tests

```bash
./gradlew test
```

La suite de pruebas verifica:
- **Lógica de dominio y servicio** (`FarmaciaServiceTest`): inicialización 4×6×6, extracción FIFO y compactación por gravedad, filtro por fabricante, reposición, aislamiento entre sesiones y reset.
- **API HTTP y validación** (`MedibotControllerTest`): flujo completo con sesiones aisladas, errores `400` de validación y formato de parámetros, y errores `404` de dispensador inexistente.
- **Salud y seguridad de origen** (`HealthAndOriginFilterTest`): `/health` sin creación de sesión y verificación `X-Origin-Verify` (`403` frente a `200`).

---

## Documentación de Despliegue

Consulta [docs/cloudflare-portfolio-integration.md](./docs/cloudflare-portfolio-integration.md) para ver los comandos de aprovisionamiento en Azure Container Apps, la configuración OIDC de GitHub Actions y la integración con el Worker de Cloudflare.
