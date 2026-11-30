# API de MiKarga (FASE B3)

Base URL: `https://<project>.supabase.co/functions/v1`.
Todas las respuestas son JSON con `Cache-Control: no-store`. Solo se acepta HTTPS
(se permite `http://localhost` para `supabase functions serve`).

## Autenticacion

Todas las funciones B3 validan el **ID token de Firebase** enviado como
`Authorization: Bearer <token>`. Despues consultan `public.users` para verificar
que el perfil esta activo y tiene el rol requerido. El gateway de Supabase tiene
`verify_jwt: false` para estas funciones.

Error uniforme:

```json
{ "error": { "code": "forbidden", "message": "Rol no autorizado para esta operacion." } }
```

| Codigo HTTP | `code` | Significado |
|---|---|---|
| 400 | `insecure_request` / `invalid_body` | Falta HTTPS o el cuerpo no es un objeto JSON |
| 401 | `unauthorized` / `invalid_token` | Falta token o es invalido/expirado |
| 403 | `forbidden` / `inactive_user` | Rol no permitido, usuario inactivo o ruta ajena |
| 404 | `route_not_found` | No existe la ruta indicada |
| 405 | `method_not_allowed` | Metodo incorrecto (ver cabecera `Allow`) |
| 422 | `invalid_position` / `invalid_batch` / `invalid_route_id` / `invalid_stops` | Validacion de entrada |
| 500 | `internal_error` | Error al persistir |

## POST /positions

Guarda posiciones GPS de forma **idempotente** por `client_id` (UUID generado en
el dispositivo). Acepta una posicion o un lote `{ "positions": [...] }` de hasta
500 elementos.

```json
{
  "client_id": "50000000-0000-4000-8000-000000000001",
  "route_id": "70000000-0000-4000-8000-000000000031",
  "lat": -16.5085,
  "lng": -68.1290,
  "speed": 12.5,
  "recorded_at": "2026-11-28T10:00:00Z"
}
```

Respuesta (posicion individual):

```json
{ "id": "<uuid>", "clientId": "<uuid>", "duplicate": false }
```

Respuesta (lote):

```json
{ "saved": 2, "duplicates": 0, "results": [] }
```

Reglas: rol `driver`; la ruta debe pertenecer al conductor (dueño de `loads.driver_id`);
`recorded_at` acepta ISO 8601 o epoch (segundos/milisegundos). Un reintento con el
mismo `client_id` devuelve `duplicate: true` y **no inserta** otra fila
(`vehicle_positions.client_id` es `unique`).

## POST /routes/optimize

Ordena las paradas vecino mas cercano y calcula ETA. Hay **una sola parada por
establecimiento** (se deduplica por `establishmentId`). Roles: `logistics`, `admin`.

```json
{
  "plant": { "lat": -16.4897, "lng": -68.1193 },
  "stops": [
    { "establishmentId": "tienda-1", "lat": -16.5085, "lng": -68.1290 },
    { "establishmentId": "tienda-2", "lat": -16.4990, "lng": -68.1170 }
  ]
}
```

Respuesta:

```json
{
  "order": [
    { "id": "stop-1", "establishmentId": "tienda-1", "seq": 1,
      "distanceMeters": 2210, "eta": "2026-11-28T10:05:19Z", "status": "pending" }
  ],
  "totalKm": 4.34,
  "etaMinutes": 9,
  "trafficUnavailable": true
}
```

## POST /routes/recalculate

Solo recalcula si hay **cambio relevante**: dos posiciones consecutivas con desvio
mayor a 300 m, incidencia de severidad alta (`high_severity_incident: true`) o
cambio en la carga (`load_changed: true`). Reordena **unicamente** las paradas
pendientes, incrementa `routes.version` y escribe `route_updates` con `calc_ms`.
Roles: `driver` (dueno de la ruta), `logistics`, `admin`.

```json
{
  "route_id": "70000000-0000-4000-8000-000000000031",
  "position": { "lat": -16.55, "lng": -68.12 },
  "positions": [
    { "lat": -16.55, "lng": -68.12 },
    { "lat": -16.551, "lng": -68.121 }
  ],
  "high_severity_incident": false,
  "load_changed": false
}
```

Sin cambio relevante:

```json
{ "recalculated": false, "version": 1, "reason": null, "calcMs": 2, "trafficUnavailable": true }
```

Con cambio relevante:

```json
{
  "recalculated": true,
  "version": 2,
  "reason": "deviation",
  "calcMs": 184,
  "order": [],
  "totalKm": 4.34,
  "etaMinutes": 9,
  "trafficUnavailable": true
}
```

Rendimiento: objetivo **p95 <= 5000 ms**, medido por `calc_ms` y por la prueba de
carga. La RPC `b3_apply_recalculation` aplica version, paradas y auditoria en una
sola transaccion; una version obsoleta se rechaza con conflicto.

## GET /routes/alternatives

`?route_id=<uuid>`. Devuelve dos alternativas (la optima y una que evita la
primera parada mas cercana). Roles: `driver` (dueno), `logistics`, `admin`.

```json
{ "alternatives": [], "trafficUnavailable": true }
```

`trafficUnavailable: true` significa que Google no entrego `duration_in_traffic`
y se uso la matriz Haversine de respaldo.

## GET /routes/geometry

`?route_id=<uuid|external_id>`. Devuelve la polilinea vial de la ruta (planta +
paradas ordenadas) calculada con Google Routes API v2. Roles: `driver` (dueno),
`logistics`, `admin`.

```json
{
  "available": true,
  "points": [{ "lat": -16.4897, "lng": -68.1193 }],
  "encodedPolyline": "...",
  "distanceMeters": 12400,
  "durationSeconds": 1800,
  "fallback": false,
  "source": "osrm_demo",
  "diagnostico": null,
  "generatedAt": "2026-11-29T23:42:00.000Z"
}
```

Si Routes API v2 no esta habilitada, la clave no tiene permiso o la llamada
falla, la funcion responde `200` con `available: false`, `fallback: true` y
`points` = planta + paradas. El campo `diagnostico` trae el motivo del rechazo
de Google, sin incluir la clave. La app conserva esa linea recta como respaldo y
guarda la geometria en Room para seguir funcionando sin red. La clave
`GOOGLE_MAPS_SERVER_KEY` nunca se envia al cliente. Cuando Google no responde,
la funcion prueba OSRM (OpenStreetMap) antes de devolver la linea recta. El campo
`source` indica `google_routes_v2`, `osrm_demo` o `null` segun el proveedor que
entrego la geometria. OSRM es el respaldo del piloto; no sustituye un contrato de
produccion.

## FASE B4: entregas, incidencias y evidencias

Todas las rutas B4 validan el ID token de Firebase y el rol contra `public.users`.
La app escribe en Room primero y reintenta con el mismo `clientId`; el backend usa ese
UUID como idempotencia, por lo que reenviar no duplica entregas ni items.

### POST /deliveries/sync

```json
{
  "clientId": "<uuid generado en el dispositivo>",
  "stopId": "<uuid o external_id de la parada>",
  "status": "completed | partial | failed",
  "items": [
    { "orderItemId": "<uuid>", "qtyDelivered": 35, "qtyPending": 5 }
  ],
  "evidencePath": "<uid>/<clientId>/foto.jpg",
  "signaturePath": "<uid>/<clientId>/firma.png"
}
```

La Edge Function llama a `b4_apply_delivery`. Las imagenes comprimidas se suben
antes al bucket privado `evidences` con la ruta `<uid>/<clientId>/<archivo>`;
despues se envia la entrega. Si todas las paradas quedan resueltas, un trigger
cierra la carga (`completed`), la ruta y devuelve el vehiculo a `available`.

### POST /deliveries/incidents

```json
{
  "clientId": "<uuid>",
  "routeId": "<uuid o external_id>",
  "type": "retraso",
  "severity": "high | critical | medium | low",
  "description": "Bloqueo de via",
  "deliveryClientId": "<uuid opcional>",
  "position": { "lat": -16.5, "lng": -68.12 }
}
```

Una incidencia `high`/`critical` dispara internamente `POST /routes/recalculate`
con `high_severity_incident=true`, reutilizando el mismo handler. **RN-15**:
tambien se considera critico un cambio de orden de paradas pendientes o un
corrimiento de ETA de **15 minutos o mas** (`eta_shift_minutes`).

### POST /deliveries/store-confirm

```json
{ "orderId": "ped-demo-001", "receivedBy": "Ana Perez" }
```

Solo `store`. El RPC valida ademas que `store_id` del pedido coincida con el
perfil autenticado; RLS impide cualquier otra escritura directa.

### GET /deliveries/history?load_id=<opcional>

Devuelve entregas con `evidenceUrl` y `signatureUrl` firmadas (TTL 3600 s),
generadas por la Edge Function con service role. La tienda solo ve las suyas y
el conductor solo las de su carga.

### GET /deliveries/supervision

Solo `logistics`/`admin`. Devuelve conductores con recorrido activo:

```json
{
  "drivers": [
    {
      "driverId": "uid_driver_001",
      "loadId": "car-demo-supervision-1",
      "routeId": "rut-demo-supervision-1",
      "nextStopId": "...",
      "nextStoreId": "...",
      "eta": "2026-11-28T12:00:00Z"
    }
  ]
}
```

**Decision:** polling corto de 15 s. Las posiciones se comparten cada 30 s y el
conjunto de conductores activos es pequeno, por lo que Realtime no aporta
suficiente valor frente a su complejidad (canales, reconexion y permisos).
La app usa este endpoint con `LaunchedEffect` y correccion de datos, y mantiene
el ultimo estado en cache para funcionar offline.

### POST /deliveries/device-token

```json
{ "token": "<fcm-token>", "action": "register | delete" }
```

Registra, actualiza o borra el token en `device_tokens` para el UID autenticado.

## FASE B4: notificaciones push (FCM HTTP v1)

Las transiciones de negocio insertan filas en `public.notification_outbox`
(asignacion de carga, incidencias altas y recalculos criticos). Se eligio un
**database webhook** de Supabase sobre `INSERT` en esa tabla porque:

- no requiere habilitar `pg_net` ni hacer HTTPS desde una transaccion SQL;
- desacopla el envio de FCM del commit de negocio;
- permite marcar `sent`/`failed` y reintentar desde la Edge Function.

Configuracion en el dashboard de Supabase (Database -> Webhooks):

- Table: `notification_outbox`, Events: `INSERT`.
- URL: `https://<project>.supabase.co/functions/v1/notifications`.
- Header: `x-mikarga-webhook-secret: <MIKARGA_WEBHOOK_SECRET>`.

Secretos necesarios: `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_PROJECT_ID`,
`MIKARGA_WEBHOOK_SECRET` y `MIKARGA_INTERNAL_SECRET` (este ultimo lo comparten
`deliveries` y `routes` para la llamada interna de recalculo). El trigger SQL
solo encola; la Edge Function construye el mensaje FCM HTTP v1 y usa el token
OAuth con scope `firebase.messaging`.

## Motor y secretos

- `functions/_shared/distance-matrix.ts`: interfaz `DistanceMatrix`, Google,
  Haversine y `FallbackDistanceMatrix`.
- `functions/_shared/nearest-neighbor.ts`, `route-planner.ts`, `change-detector.ts`,
  `distance-cache.ts`: modulos puros, testeables con Deno.
- La clave de servidor de Google **solo** se lee en `routes/index.ts` desde
  `GOOGLE_MAPS_SERVER_KEY` (`supabase secrets set GOOGLE_MAPS_SERVER_KEY=...`).
  Nunca se envia a la app ni se guarda en `local.properties`.

## Comandos

```bash
cd backend/supabase/functions
deno test && deno check _shared/*.ts positions/*.ts routes/*.ts \
  deliveries/*.ts notifications/*.ts tests/*.ts
deno fmt --check && deno lint

k6 run -e BASE_URL=https://<project>.supabase.co/functions/v1 \
  -e TOKEN=<firebase-id-token> load-tests/b3_positions_routes.js
```

## FASE B5: dashboard y health

Base URL y reglas generales idénticas a las secciones B3/B4: solo HTTPS,
`Cache-Control: no-store` y respuestas JSON. Las secciones anteriores se
mantienen vigentes.

### POST /dashboard

Único endpoint de lectura del dashboard web. Todas las acciones se envían como
JSON con un campo `action`:

```json
{
  "action": "deliveries",
  "status": "partial",
  "from": "2026-11-21T00:00:00Z",
  "to": "2026-11-28T23:59:59Z"
}
```

| `action` | Parámetros | Respuesta |
| --- | --- | --- |
| `session` | ninguno | Objeto plano `uid`, `role`, `name`, `active` del perfil autenticado |
| `fleet` | ninguno | `drivers[]` (conductor, vehículo, carga, ruta, versión, última posición, próxima parada y ETA) y `totals` (`active`, `available`, `outOfService`) |
| `deliveries` | `from`, `to`, `status`, `storeId`, `driverId` (opcionales) | `deliveries[]` con entregas reales y pendientes derivadas; sin paginación |
| `deliveryDetail` | `id` (UUID obligatorio; puede ser id de entrega o de parada pendiente) | `delivery` con ítems, incidencias y URLs firmadas, o `null` |
| `reportSummary` | `from`, `to` (obligatorios) | `summary` con totales por estado, km, duración y puntualidad |
| `reportPeriods` | `from`, `to` (obligatorios), `bucket` (`day` por defecto, `week`, `month`) | `periods[]` para gráficas y CSV |
| `driverPerformance` | `from`, `to` (obligatorios) | `drivers[]` con rendimiento por conductor |

`status` admite `pending`, `completed`, `partial` y `failed`. `pending` se
sintetiza desde `route_stops` sin entrega asociada; no es una fila de
`deliveries`. `storeId` debe ser UUID y `driverId` una cadena no vacía. Las
fechas `from`/`to` aceptan ISO 8601 y `from` no puede ser posterior a `to`.

Ejemplos de respuesta:

```json
{ "uid": "uid_admin_001", "role": "admin", "name": "Administrador", "active": true }
```

```json
{
  "drivers": [
    {
      "driverId": "uid_driver_001",
      "driverName": "Conductor 1",
      "vehicleId": "<uuid>",
      "plate": "1234-ABC",
      "loadId": "<uuid o external_id>",
      "routeId": "<uuid o external_id>",
      "version": 2,
      "lat": -16.5085,
      "lng": -68.1290,
      "speed": 12.5,
      "recordedAt": "2026-11-28T10:00:00Z",
      "nextStopId": "<uuid o external_id>",
      "nextStoreName": "Tienda Sopocachi",
      "eta": "2026-11-28T10:05:00Z"
    }
  ],
  "totals": { "active": 2, "available": 1, "outOfService": 0 }
}
```

```json
{
  "deliveries": [
    {
      "id": "<uuid>",
      "status": "partial",
      "storeName": "Tienda Sopocachi",
      "driverName": "Conductor 1",
      "loadId": "<uuid o external_id>",
      "routeId": "<uuid o external_id>",
      "seq": 1,
      "eta": "2026-11-28T10:05:00Z",
      "createdAt": "2026-11-28T10:05:00Z",
      "evidenceUrl": "<URL firmada, TTL 3600>",
      "signatureUrl": "<URL firmada, TTL 3600>",
      "receivedBy": "Ana Perez"
    }
  ]
}
```

```json
{
  "delivery": {
    "id": "<uuid>",
    "status": "partial",
    "storeName": "Tienda Sopocachi",
    "driverName": "Conductor 1",
    "loadId": "<uuid o external_id>",
    "routeId": "<uuid o external_id>",
    "createdAt": "2026-11-28T10:05:00Z",
    "receivedBy": "Ana Perez",
    "evidenceUrl": "<URL firmada, TTL 3600>",
    "signatureUrl": "<URL firmada, TTL 3600>",
    "items": [ { "productName": "Leche 1 L", "qtyDelivered": 8, "qtyPending": 4 } ],
    "incidents": [ { "type": "retraso", "severity": "high", "description": "Bloqueo de via", "createdAt": "2026-11-28T10:04:00Z" } ]
  }
}
```

```json
{
  "summary": {
    "total": 27,
    "completed": 20,
    "pending": 3,
    "partial": 3,
    "failed": 1,
    "distanceKm": 84.6,
    "durationMinutes": 320.5,
    "onTime": 21,
    "late": 3
  }
}
```

```json
{
  "periods": [
    { "period": "2026-11-28", "total": 10, "completed": 8, "pending": 1, "partial": 1, "failed": 0, "distanceKm": 24.3, "durationMinutes": 95.2 }
  ]
}
```

```json
{
  "drivers": [
    { "driverId": "uid_driver_001", "driverName": "Conductor 1", "total": 9, "completed": 8, "partial": 1, "failed": 0, "distanceKm": 31.2, "durationMinutes": 120.4, "highIncidents": 1, "completionRate": 0.8889 }
  ]
}
```

#### Autorización y errores

- Requiere `Authorization: Bearer <firebase-id-token>` y un perfil activo en
  `public.users` con rol `admin` o `logistics`. Un token de `driver` o `store`
  devuelve 403 aunque sea válido.
- Las RPCs B5 se invocan desde la Edge Function; el navegador nunca recibe la
  `service_role` ni accede directamente a tablas protegidas.
- Sobre `/dashboard` solo se admite `POST`; otro método responde 405 con
  `Allow: POST`.
- Sobre `/health` se admiten `GET` y `HEAD`; otro método responde 405 con
  `Allow: GET, HEAD`.
- Un `id` de `deliveryDetail` que no existe devuelve `200` con
  `{ "delivery": null }`, no un 404.

Sobre la misma forma de error uniforme de las secciones B3/B4:

```json
{ "error": { "code": "forbidden", "message": "Rol no autorizado para esta operacion." } }
```

| HTTP | `code` | Significado |
| --- | --- | --- |
| 400 | `insecure_request` / `invalid_body` | Falta HTTPS o el cuerpo no es un objeto JSON |
| 401 | `unauthorized` / `invalid_token` | Falta token o es inválido/expirado |
| 403 | `forbidden` / `inactive_user` | Rol no permitido, usuario inactivo o sin perfil en MiKarga |
| 405 | `method_not_allowed` | Método incorrecto (ver cabecera `Allow`) |
| 422 | `invalid_action` / `invalid_status` / `invalid_store_id` / `invalid_driver_id` / `invalid_id` / `invalid_range` / `invalid_bucket` | Validación de parámetros B5 |
| 500 | `internal_error` | Fallo al consultar las RPCs o al firmar evidencias |

#### URLs de evidencia firmadas

`deliveryDetail` (y el listado `deliveries`) devuelve `evidenceUrl` y
`signatureUrl` generadas por la Edge Function con `service_role` sobre el bucket
privado `evidences`. El TTL es de **3600 segundos**. Las URLs son temporales: no
se guardan en la base de datos, no se registran en logs y el dashboard debe
volver a pedirlas cuando expiren. Storage mantiene RLS: una URL firmada no
equivale a acceso directo al objeto.

### GET /health

Endpoint público de disponibilidad, sin autenticación y sin secretos. Lo consulta
`health.yml` cada 10 minutos con un timeout de 3 segundos (SLO de respuesta).

```http
GET /functions/v1/health
HEAD /functions/v1/health
```

Respuesta correcta de `GET`:

```json
{ "status": "ok", "time": "2026-11-28T15:00:00.000Z" }
```

- `200`: `status` es `ok` y `time` es una marca ISO 8601 en UTC. `HEAD` responde
  `200` sin cuerpo.
- `405`: método distinto de `GET`/`HEAD`, con cabecera `Allow: GET, HEAD` y el
  sobre de error `method_not_allowed`.
- `400`: petición sin HTTPS (`insecure_request`).
- No requiere token, no lee datos de negocio y responde `Cache-Control: no-store`.
- `health.yml` usa `PRODUCTION_SUPABASE_URL` y `curl --max-time 3`: exige código
  200 y `.status == "ok"`; el `time` se usa como referencia, no como condición.
- Un `200` confirma que la función está desplegada y responde; no sustituye las
  pruebas de RLS, sincronización ni reglas de negocio.

### Verificación B5

```bash
cd backend/supabase/functions
deno fmt --check && deno lint && deno test
deno check dashboard/index.ts health/index.ts

curl -i -m 3 https://<project>.supabase.co/functions/v1/health
curl -i -X POST -m 3 https://<project>.supabase.co/functions/v1/health
```

El monitor y la respuesta ante fallos se describen en
[docs/MONITOREO.md](MONITOREO.md).
