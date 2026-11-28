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
- Header: `x-mikarga-webhook-secret: <SUPABASE_WEBHOOK_SECRET>`.

Secretos necesarios: `FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_PROJECT_ID`,
`SUPABASE_WEBHOOK_SECRET` y `MIKARGA_INTERNAL_SECRET` (este ultimo lo comparten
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
