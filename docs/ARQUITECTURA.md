# Arquitectura - MiKarga (estado FASE B5)

MiKarga es una plataforma logística para PIL Andina S.A. (La Paz y El Alto) con
tres superficies de cliente: la app Android (flavors `demo` y `full`), el
dashboard web y las tareas automáticas de CI/CD y monitorización. La fase B4
(entregas, incidencias, evidencias y notificaciones) está cerrada; B5 añade el
dashboard React/TS, las Edge Functions `dashboard` y `health`, las RPCs de
consulta, la observabilidad y el pipeline completo de despliegue.

La fuente de verdad del esquema es `backend/supabase/migrations/`; la de los
contratos HTTP es [docs/api.md](api.md).

## Visión general

```mermaid
flowchart TB
  subgraph Clientes
    AND["App Android<br/>Compose + MVVM + Hilt<br/>demo / full"]
    WEB["Dashboard web<br/>React + TS + Vite<br/>Leaflet + Firebase Auth"]
  end

  subgraph Firebase
    FAUTH["Firebase Auth<br/>ID token por rol"]
    FCM["Cloud Messaging<br/>outbox -> FCM HTTP v1"]
    CRASH["Crashlytics + Analytics<br/>eventos operativos"]
    DIST["App Distribution<br/>testers del piloto"]
  end

  subgraph Supabase
    EDGE["Edge Functions (Deno)<br/>resolve-username, admin-users,<br/>positions, routes, deliveries,<br/>notifications, dashboard, health"]
    SQL["PostgreSQL 15+<br/>RLS + RPCs B2/B3/B4/B5"]
    STORE["Storage privado<br/>bucket evidences"]
  end

  subgraph CI["GitHub Actions"]
    CIW["ci.yml<br/>android / dashboard / backend / instrumented<br/>+ distribute (develop)"]
    CDW["cd-backend.yml<br/>main + aprobación production"]
    HEALTHW["health.yml<br/>cron 10 min, timeout 3 s"]
    RELEASE["release.yml<br/>tag v*"]
  end

  AND -->|"HTTPS + Bearer ID token"| EDGE
  WEB -->|"HTTPS + Bearer ID token"| EDGE
  WEB -->|"auth web (admin/logistics)"| FAUTH
  AND -->|"login por rol"| FAUTH
  FAUTH -.->|"verificación del token"| EDGE
  EDGE --> SQL
  EDGE -->|"URLs firmadas TTL 3600"| STORE
  FCM --> AND
  AND --> CRASH
  DIST --> AND
  CIW --> AND
  CIW --> WEB
  CIW --> EDGE
  CDW --> SQL
  CDW --> EDGE
  HEALTHW -->|"GET /health"| EDGE
  RELEASE --> AND
```

Las líneas discontinuas son comprobaciones de confianza; el resto son flujos de
datos. Todo el tráfico es HTTPS (en desarrollo local se permite
`http://localhost` con `supabase functions serve`).

## Capa Android

- **UI (`ui`)**: pantallas Compose, Material 3 y un `ViewModel` por pantalla.
  Estado expuesto con `StateFlow` y navegación con Navigation Compose.
- **Dominio (`domain`)**: modelos puros, contratos de repositorio, casos de uso y
  reglas de negocio (vecino más cercano, capacidad, cambio relevante). Sin
  dependencias de Android.
- **Datos (`data`)**: Room (`MiKargaDatabase`, DAOs), Retrofit/OkHttp y
  implementaciones de repositorio que traducen entidades, DTOs y modelos.
- **Inyección (`di`)**: módulos Hilt con KSP; `DemoRepositoryModule` enlaza los
  repositorios falsos del flavor `demo` y `full` usa los reales de Supabase.
- **Sincronización**: la app escribe primero en Room. WorkManager sincroniza
  posiciones (cada 30 s configurables durante un recorrido activo), entregas,
  incidencias y tokens FCM con reintento y backoff. El mismo `client_id` se
  reenvía en cada reintento: el backend lo usa como idempotencia, por lo que no
  duplica filas.
- **Caché y offline**: la última carga/ruta conocida se mantiene disponible para
  operar sin red; la UI muestra el estado `Pendiente de sincronizar`.
- **Flavors**: `demo` (sin red, simulador y datos falsos) y `full` (Auth, GPS,
  FCM y Storage reales). `debug`/`staging` apuntan a staging; `release` apunta a
  producción y habilita R8.

## Capa dashboard (B5)

- React + TypeScript + Vite, con Firebase Auth para sesión y Supabase JS para
  datos. Las variables `VITE_*` son públicas por diseño: solo contienen URL y
  claves anónimas/publicadas; la `service_role` nunca llega al navegador.
- Acceso restringido a los roles `admin` y `logistics` activos. `driver` y
  `store` reciben 403 en la Edge Function `dashboard` aunque tengan token válido.
- Vistas: mapa de flota con Leaflet (posiciones y estado de cargas), listado de
  entregas con filtros, detalle de entrega con evidencia firmada, reportes con
  gráficas y exportación CSV.
- Todas las lecturas sensibles pasan por `POST /dashboard` (acciones `session`,
  `fleet`, `deliveries`, `deliveryDetail`, `reportSummary`, `reportPeriods` y
  `driverPerformance`); el dashboard no consulta tablas protegidas de forma
  directa salvo lo permitido por RLS al usuario autenticado.

## Backend Supabase

### Base de datos

- PostgreSQL 15+ con RLS habilitado en todas las tablas y políticas explícitas
  por rol. Identificadores `uuid` (salvo `users.id`, que es el UID de Firebase),
  `timestamptz` y nombres `snake_case`.
- Reglas en base: una sola carga activa por vehículo y conductor, capacidad de
  carga calculada desde `order_items` y `products.weight_kg`, unicidad de
  `client_id` para posiciones y de `route_stop_id` para entregas.
- RPCs por fase: B2 (`b2_*`, negocio y flujo del conductor), B3
  (`b3_apply_recalculation`), B4 (`b4_apply_delivery` y apoyo de entregas) y B5
  (`b5_assert_dashboard_access` y `b5_dashboard_*`, consultas de solo lectura
  ejecutadas solo por `service_role`). No hay vistas nuevas en B5. Catálogo
  detallado en [docs/modelo-datos.md](modelo-datos.md).
- Las entregas `pending` **no** son filas de `deliveries`: se derivan de
  `route_stops` sin entrega asociada (ver modelo de datos).

### Edge Functions

| Función | Roles | Responsabilidad |
| --- | --- | --- |
| `resolve-username` | pública | Nombre de usuario -> correo con respuesta genérica |
| `admin-users` | `admin` | Alta, edición y activación de usuarios en Firebase + `users` |
| `positions` | `driver` (dueño de la ruta) | Inserción idempotente de GPS, lote hasta 500 |
| `routes` | `driver`, `logistics`, `admin` | Optimización, recálculo y alternativas (p95 <= 5 s) |
| `deliveries` | `driver`, `store`, `logistics`, `admin` | Sync de entregas, incidencias, confirmación, historial, supervisión y token FCM |
| `notifications` | webhook interno | FCM HTTP v1 desde `notification_outbox` |
| `dashboard` | `admin`, `logistics` | Acciones de consulta del panel web y URLs firmadas |
| `health` | pública | `GET /health` para monitorización (sin autenticación) |

El gateway tiene `verify_jwt: false` en las funciones que validan el token por
código (necesario para el webhook y para `health`). La validación se hace en la
función: token de Firebase, perfil activo en `public.users` y rol autorizado.
La clave de Google Maps de servidor solo se lee en `routes` desde
`GOOGLE_MAPS_SERVER_KEY`; nunca se envía a los clientes.

## Fronteras de seguridad

| Frontera | Regla |
| --- | --- |
| Transporte | Solo HTTPS; se rechaza cualquier otra esquema fuera de `localhost` |
| Identidad | Firebase ID token (`Authorization: Bearer`) verificado en cada Edge Function |
| Autorización | Rol de negocio en `public.users` + RLS; dueño de ruta/carga/tienda en las operaciones sensibles |
| Dashboard | Solo `admin`/`logistics`; sin `service_role` en el bundle; URLs de evidencia firmadas con TTL 3600 |
| Storage | Bucket `evidences` privado; rutas `<uid>/<clientId>/<archivo>`; lectura según rol |
| Secretos | GitHub Secrets y Supabase Secrets; nunca en el repositorio ni en `local.properties` versionado |
| Datos de observabilidad | Sin tokens, contraseñas, coordenadas exactas ni PII en Analytics/Crashlytics |

## CI/CD y calidad

- `ci.yml`: jobs `android` (ktlint, detekt, builds `fullDebug`/`demoDebug`,
  pruebas unitarias de ambos flavors y JaCoCo), `backend` (Deno fmt/lint/check/test
  y pruebas SQL con Supabase local), `dashboard` (lint, format, typecheck, test y
  build) e `instrumented` (Compose/Espresso en emulador API 34). En `develop`,
  el job `distribute` compila `fullRelease` firmado con R8 y lo publica en
  Firebase App Distribution.
- `cd-backend.yml`: al llegar a `main`, aplica `supabase db push` y despliega
  las Edge Functions en producción con **aprobación manual** del entorno
  `production`.
- `health.yml`: consulta `GET /health` cada 10 minutos con timeout de 3 s
  usando `PRODUCTION_SUPABASE_URL`.
- `release.yml`: al crear un tag `v*` repite la verificación y publica el artefacto.
- R8 activo en `release`; cobertura JaCoCo objetivo **>= 80 % en `domain` y
  `data`**; Compose/Espresso para flujos críticos de UI.
- La rama `release/*` y el tag `v*` solo se crean cuando **todas** las
  verificaciones están en verde. No se hace push directo a `main`.

Secretos de CI esperados (solo nombres): `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `FIREBASE_TOKEN`,
`FIREBASE_APP_ID_FULL`, `SUPABASE_ACCESS_TOKEN`, `SUPABASE_PROJECT_REF`,
`SUPABASE_DB_PASSWORD` y `PRODUCTION_SUPABASE_URL`.

## Observabilidad

- Health check público con SLO de 3 s y frecuencia de 10 min.
- Crashlytics para fallos fatales/no fatales con claves de contexto; Analytics
  para `ruta_iniciada`, `ruta_finalizada`, `parada_completada`,
  `incidencia_registrada`, `notificacion_abierta` y `recalculo_recibido`.
- Auditoría en `audit_log`, `route_updates.calc_ms` (p95 de recálculo) y
  `notification_outbox.status`. Plan completo en
  [docs/MONITOREO.md](MONITOREO.md).

## Decisiones arquitectónicas

| Decision | Motivo |
| --- | --- |
| Kotlin + Compose + MVVM | UI declarativa, testeable y con ViewModel por pantalla |
| Hilt con KSP | Inyección compatible con Kotlin y KSP del proyecto |
| Room + WorkManager | Base del enfoque offline-first y sincronización idempotente |
| RPCs para consultas del dashboard | Un único contrato versionado, RLS y auditoría centralizadas |
| Service role solo en Edge Functions | Evita exponer privilegios en Android o en el navegador |
| Health sin autenticación | Permite monitorización externa sin credenciales ni secretos |
| Polling corto de supervisión (15 s) | Conjunto pequeño de conductores activos; menos complejo que Realtime |
| R8 solo en release | Ofuscación y tamaño sin frenar el ciclo de debug/staging |

## Documentación relacionada

- [Modelo de datos y RPCs](modelo-datos.md) · [Contratos HTTP](api.md) ·
  [Autenticación y roles](autenticacion-roles.md)
- [Despliegue](DESPLIEGUE.md) · [Monitorización](MONITOREO.md) ·
  [Rollback](ROLLBACK.md)
- [Manual de usuario](MANUAL_USUARIO.md) ·
  [Pruebas y piloto B5](B5_PRUEBAS_Y_PILOTO.md)
