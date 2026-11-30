# FASE B5 - Pruebas y piloto

**Estado: verificación local ejecutada; piloto parcial con evidencia real.**
Este documento registra los resultados ejecutados en local y contra el entorno
real de Supabase/Firebase. Las casillas que requieren CI, redespliegue,
credenciales faltantes o pilotaje permanecen en **Pendiente de ejecución** o
**Parcial**; no se marcan como correctas solo por estar implementadas en el
código.

Alcance: cierre de B5 (dashboard web, Edge Functions `dashboard`/`health`, RPCs
`b5_dashboard_*`, CI/CD, Crashlytics/Analytics, pruebas UI y R8) sobre B4, que
ya está completado.

## 1. Resumen de pruebas

| ID | Suite | Comando / verificacion | Entorno | Estado | Evidencia |
| --- | --- | --- | --- | --- | --- |
| T-01 | Android unit (`demoDebug`) | `.\gradlew.bat testDemoDebugUnitTest` | Local / CI | Ejecutado localmente | 44 suites / 220 tests, 0 fallos (`app/build/test-results/testDemoDebugUnitTest/`) |
| T-02 | Android unit (`fullDebug`) | `.\gradlew.bat testFullDebugUnitTest` | Local / CI | Ejecutado localmente | 59 suites / 287 tests, 0 fallos (`app/build/test-results/testFullDebugUnitTest/`) |
| T-03 | UI Compose/Espresso | `.\gradlew.bat connectedDemoDebugAndroidTest` (CI) y `connectedFullDebugAndroidTest` (local) | Dispositivo/emulador API 34 | Pendiente de ejecución | APKs `androidTest` de ambos flavors compilados; sin dispositivo local |
| T-04 | Estilo y analisis | `.\gradlew.bat ktlintCheck detekt` | Local / CI | Ejecutado localmente | `BUILD SUCCESSFUL` |
| T-05 | Cobertura domain/data | `.\gradlew.bat jacocoDebugUnitTestReport jacocoFullDebugUnitTestReport jacocoTestCoverageVerification jacocoFullDebugUnitTestCoverageVerification` | Local / CI | Ejecutado localmente | demo 83.60 % (verificación previa); full 80.11 % (15.530/19.387 instrucciones), verificación obligatoria reejecutada el 2026-11-30 |
| T-06 | Build release con R8 | `.\gradlew.bat assembleFullRelease` con keystore de CI | CI (secretos) | Parcial | R8/shrink ejecutados; `app-full-release-unsigned.apk` generado. Firma real pendiente de secretos |
| T-07 | Dashboard | `npm ci && npm run typecheck && npm run lint && npm run format:check && npm run test -- --run && npm run build` | Local / job `dashboard` | Ejecutado localmente | 54/54 tests, sin `any`, build OK; cobertura informativa 80.52 % statements |
| T-08 | Edge Functions (Deno) | `deno fmt --check && deno lint && deno test && deno check dashboard/index.ts health/index.ts` | Local / job `backend` | Ejecutado localmente | 98/98 tests, 0 fallos; fmt/lint/check OK (Deno 2.9.6) |
| T-09 | SQL y RLS | `supabase db reset && supabase test db` (o `./supabase/dev/run_local_checks.ps1`) | Local supabase | Parcial | Harness SQL local: 157 PASS, migraciones/seed/pruebas aplicados. `supabase db reset` pendiente (CLI no instalada; CI la ejecuta) |
| T-10 | CI completa | Jobs `android`, `backend`, `dashboard` e `instrumented`; distribucion de `fullRelease` en `develop` | GitHub Actions | Pendiente de ejecución | — |
| T-11 | CD backend | `cd-backend.yml` en `main` con aprobacion manual de `production` | GitHub Actions | Pendiente de ejecución | — |
| T-12 | Health monitor | `health.yml`: cron 10 min, timeout 3 s, cuerpo ISO 8601 | Staging / produccion | Pendiente de ejecución | — |
| T-13 | Smoke App Distribution | Instalar build del grupo de testers y completar login + ruta + entrega | Dispositivo piloto | Pendiente de ejecución | — |

Fecha de verificación local: **2026-11-28**; verificaciones API/piloto:
**2026-11-29**; reverificación Android `fullDebug`: **2026-11-30**.
Responsable del piloto: **Pendiente de asignar**.
Resultado global: verificación local **OK**; P-01, P-20 y P-21 **Ejecutados**;
P-02/P-17/P-18/P-19/P-23 **Parciales** (ver §6). CI, pruebas instrumentadas y
cierre del piloto **Pendientes de ejecución**. La mejora de ruta completa, GPS
real y panel de simulación (§6.7) quedó verificada por unit tests y build
`fullDebug`; su comprobación en el dispositivo del piloto está pendiente.

## 2. Cobertura

Umbral obligatorio segun `AGENTS.md`: **>= 80 % en `domain` y `data`**. Los
reportes se generan con `jacocoDebugUnitTestReport` y
`jacocoFullDebugUnitTestReport`. Las tareas `jacocoTestCoverageVerification` y
`jacocoFullDebugUnitTestCoverageVerification` son obligatorias (sin flags) y
rompen el build si la cobertura baja del umbral.

| Modulo | Paquete / ruta | Cobertura minima | Cobertura obtenida | Estado |
| --- | --- | --- | --- | --- |
| Android `domain` + `data` (`demoDebug`) | `app/src/main/java/bo/umsa/mikarga/{domain,data}/**` | 80 % | 83.60 % (9.699/11.601 instrucciones) | Ejecutado localmente |
| Android `domain` + `data` (`fullDebug`) | `app/src/main/java/bo/umsa/mikarga/{domain,data}/**` | 80 % | 80.11 % (15.530/19.387 instrucciones) | Ejecutado localmente el 2026-11-30 |
| Dashboard | `dashboard/src/**` (vitest coverage) | Informativo | 80.52 % statements, 85.32 % branches | Ejecutado localmente |
| Backend compartido | `backend/supabase/functions/_shared/**` | Informativo | No medido | Sin reporte de cobertura Deno |

La cifra de `demoDebug` corresponde a la verificación previa; el cambio de
ruta completa/GPS real no ejecutó `demoDebug` por decisión del piloto y solo se
reverificó `fullDebug`, que es el flavor usado en el dispositivo real.

Si algun modulo obligatorio queda por debajo del 80 %, el PR no se aprueba y
no se crea la rama `release/*` ni el tag `v*`.

## 3. Pendientes

- [ ] Credenciales reales de los cuatro roles (verificadas: `admin`, `logistica`,
      `jquispe` y Sopocachi). `jramirez`/`cmamani` descartados; falta asignar
      conductores para R2 y R3.
- [ ] Token Firebase valido para `POST /dashboard` (obtenido para los roles
      verificados; ver §6).
- [ ] Secretos de CI configurados (no se registran valores en este documento).
- [ ] Keystore de release restaurado desde `KEYSTORE_BASE64` en el runner.
- [ ] Grupo de testers de App Distribution y dispositivos del piloto.
- [ ] Capturas reales para los marcadores de
      [docs/MANUAL_USUARIO.md](MANUAL_USUARIO.md).
- [ ] Medir p95 de `route_updates.calc_ms` (objetivo <= 5 s) con carga real.
- [ ] Verificar expiracion efectiva de URLs firmadas (TTL 3600 s).
- [ ] Ejecucion de T-03 (instrumentadas), T-10 a T-13 (CI/CD y smoke) y del
      piloto P-01 a P-23 con evidencia adjunta.
- [ ] Verificacion end-to-end dashboard ↔ Supabase/Firebase con credenciales
      reales (el backend usa el UID verificado del token Firebase).
- [ ] Firma real del `fullRelease` desde `KEYSTORE_BASE64` y distribucion al
      grupo de testers.
- [ ] Aprobacion manual de `production` en `cd-backend.yml`.
- [ ] Instalar el APK `fullDebug` actual en `RZ8R90Z44XE` y verificar en el
      dispositivo: marcador “Mi ubicación (GPS)” con GPS real, botón que abre la
      ruta completa con todas las paradas pendientes y ausencia de controles de
      simulación en `full` (panel plegable solo en `demo`).

## 4. Piloto de tres rutas en La Paz

Escenario: tres rutas de un dia en zonas de La Paz, con conductores sembrados
`jquispe` (R1), `jramirez` (R2) y `cmamani` (R3). Las tiendas son Sopocachi,
Miraflores y San Pedro (usuarios de tienda segun el seed). Los nombres de
conductor/tienda coinciden con [docs/modelo-datos.md](modelo-datos.md).

| Ruta | Zona | Conductor | Tiendas | Caso principal |
| --- | --- | --- | --- | --- |
| R1 | Sopocachi | `jquispe` | Sopocachi y una segunda parada | Entrega completa, evidencia y recepcion de tienda |
| R2 | Miraflores | `jramirez` — descartado, pendiente de reemplazo | Miraflores y dos paradas mas | Entrega parcial, incidencia alta y recalculo |
| R3 | San Pedro | `cmamani` — descartado, pendiente de reemplazo | San Pedro y una segunda parada | Offline, reintento e idempotencia |

Prerrequisitos del piloto: B4 desplegado, migracion B5 aplicada, functions
`dashboard` y `health` desplegadas, build `fullRelease` distribuido (o
`app-full-debug.apk` local) instalado y permiso de notificaciones concedido
(Android 13+).

### Checklist de ejecucion

| ID | Verificacion | Pasos y resultado esperado | Estado |
| --- | --- | --- | --- |
| P-01 | Login admin/logistics en web | Entrar al dashboard con `admin` y con `logistica`; `session` devuelve el rol correcto. Un `driver`/`store` debe recibir 403 | **Ejecutado**: API 200/`admin`, 200/`logistics`, 403 para `driver`/`store`; web 200 tras deploy con CORS (§6.1) |
| P-02 | Login driver en Android | Entrar como `jquispe`, `jramirez` y `cmamani` en dispositivos distintos; cada uno ve solo su carga | **Parcial**: login API de `jquispe` OK; `jramirez`/`cmamani` descartados (H-02) y no hay reemplazo; sin verificación de carga propia en UI |
| P-03 | Login store en Android | Entrar como la tienda de Sopocachi; solo ve sus pedidos | Pendiente de ejecución |
| P-04 | Creacion de carga R1 | Logistica aprueba pedidos y crea la carga con conductor/vehiculo; se validan capacidad y carga activa unica | Pendiente de ejecución |
| P-05 | Optimizacion R1 | Calcular ruta por vecino mas cercano; una parada por establecimiento, ETA y `total_km` visibles | Pendiente de ejecución |
| P-06 | Inicio de ruta y GPS R1 | Pulsar **Iniciar ruta**; se registran posiciones cada 30 s y aparece en supervision | Pendiente de ejecución |
| P-07 | Entrega completa R1 | Registrar entrega completa con foto y firma; se sube al bucket privado y la parada pasa a `completed` | Pendiente de ejecución |
| P-08 | Recepcion de tienda R1 | La tienda confirma su pedido; no puede confirmar pedidos ajenos; historial muestra evidencia firmada TTL 3600 | Pendiente de ejecución |
| P-09 | Entrega parcial R2 | Entregar 8 de 12 unidades, 4 pendientes; `delivery_items` guarda ambas cantidades y el pedido queda `partial` | Pendiente de ejecución |
| P-10 | Pendientes derivados R2 | En dashboard y app, la parada sin entrega aparece como pendiente; **no** existe fila `deliveries` con estado pendiente | Pendiente de ejecución |
| P-11 | Incidencia alta R2 | Registrar incidencia `high` con descripcion; se dispara recalculo y notificacion FCM al conductor y logistica | Pendiente de ejecución |
| P-12 | Desvio y recalculo R2 | Provocar desvio > 300 m en dos posiciones consecutivas; se reordenan solo pendientes, sube `version` y `calc_ms` <= 5000 ms (p95) | Pendiente de ejecución |
| P-13 | Corrimiento de ETA R2 | Verificar notificacion critica por shift de ETA >= 15 min (RN-15) y evento `recalculo_recibido` | Pendiente de ejecución |
| P-14 | Offline R3 | Con modo avion, abrir ruta cacheada, registrar entrega e incidencia; la app muestra **Pendiente de sincronizar** tras cerrar y reabrir | Pendiente de ejecución |
| P-15 | Sync R3 y reintento | Al recuperar red, WorkManager sube evidencia y envia entrega/incidencia con el mismo `client_id`; no hay duplicados | Pendiente de ejecución |
| P-16 | Supervision Android | Logistica ve R1/R2/R3 activas con próxima parada y ETA; polling de 15 s y cache offline | Pendiente de ejecución |
| P-17 | Dashboard flota (admin) | Abrir mapa Leaflet; marcadores con patente, conductor, estado y ultima posicion de las rutas activas | **Parcial**: UI muestra totales reales (1/2/0) y estado vacío; no hay conductores activos para validar marcadores (§6.4, §6.5) |
| P-18 | Dashboard entregas (logistica) | Filtrar por estado, tienda, conductor y rango de fechas; R2 parcial aparece con sus incidencias | **Parcial**: UI carga filtros y 1 fila real; R2 parcial/incidencias aún no existen (§6.4, §6.5) |
| P-19 | Detalle y evidencia | Abrir detalle de R1 y R2; fotos/firmas se muestran con URLs firmadas de TTL 3600 | **Parcial**: `deliveryDetail` 200 sin evidencia aún; TTL no verificable (§6.4) |
| P-20 | Reportes y CSV | Revisar `reportSummary`, `reportPeriods` y `driverPerformance`; cambiar granularidad y exportar CSV con los mismos filtros | **Ejecutado**: RPC 200, UI con rango ajustado, cambio de granularidad y CSV descargado (§6.4, §6.5) |
| P-21 | Health y monitor | `GET /health` responde 200 en < 3 s; `POST` responde 405 con `Allow: GET, HEAD` | **Ejecutado**: 200 en 215/304 ms; `POST` 405 con `Allow: GET, HEAD` (§6) |
| P-22 | Observabilidad | Eventos `ruta_iniciada`, `ruta_finalizada`, `parada_completada`, `incidencia_registrada`, `notificacion_abierta` y `recalculo_recibido` presentes; sin PII en parametros | Pendiente de ejecución |
| P-23 | Seguridad | RLS activo en todas las tablas, `anon` sin acceso, bucket `evidences` privado y `service_role` ausente en cliente | **Parcial**: `anon` devuelve `[]` en `users`; listado de `evidences` solo con token; metadata del bucket requiere confirmación (H-03) |

### Criterios de aceptacion del piloto

- Los 23 checks estan ejecutados con evidencia adjunta; ninguno queda en
  **Pendiente de ejecución** al cierre.
- No hay duplicados por `client_id`, ni entregas pendientes insertadas como
  filas en `deliveries`.
- p95 de recalculo <= 5 s y sin reordenacion de paradas ya completadas.
- `driver` y `store` no pueden usar el dashboard; cada uno ve solo sus datos.
- No aparecen secretos, tokens ni URLs de evidencia en logs o analytics.

## 5. Registro de hallazgos

| ID | Severidad | Descripcion | Entorno / version | Evidencia | Estado | Responsable |
| --- | --- | --- | --- | --- | --- | --- |
| H-01 | Alta | La Edge Function `dashboard` no respondía `OPTIONS` ni devolvía `Access-Control-Allow-Origin`; el login web fallaba por CORS | Supabase `qumihxpcrzmssddfkyke`, dashboard local | Preflight 405 antes del fix; 204 + ACAO después; login web OK | **Resuelto** con deploy de `ad722ca` y P-01 ejecutado | Pendiente de asignar |
| H-02 | Media | `jramirez@mikarga.bo` y `carlos.mamani@mikarga.bo` devuelven `400 INVALID_LOGIN_CREDENTIALS`; además no aparecen en `public.users` | Firebase Auth real / `admin-users list` | Respuestas en §6; `admin-users list` devuelve 5 usuarios sin estos `username` | **Descartados por decisión del piloto**; R2/R3 quedan pendientes de conductor | Pendiente de asignar |
| H-03 | Media | `GET /storage/v1/bucket/evidences` responde `400 NoSuchBucket` mientras `POST /storage/v1/object/list/evidences` responde `200 []`; no hay evidencia concluyente de privacidad | Supabase Storage real | Respuestas en §6 | Pendiente de confirmar con SQL/CLI | Pendiente de asignar |
| H-04 | Media | La CLI `supabase` no estaba en el `PATH` y no hay remote de Git; el deploy se resolvió con `npx -y supabase` | Entorno local | Deploy de `dashboard` confirmado; `git remote -v` vacío | Parcial: deploy OK; CI real sigue bloqueada | Pendiente de asignar |
| H-05 | Media | El mapa de la app dibujaba una línea recta entre planta y paradas, sin geometría de calles, desvíos ni caminos | Flavor `full`, ruta R1 | `Ruta.trazado = planta + paradas`; Google devolvió 403 por facturación/permisos; usuario confirmó visualmente el trazado por calles | **Resuelto** con geometría vial OSRM desplegada y verificación visual del usuario (§6.6) | Pendiente de asignar |

Firma del piloto: **Pendiente de ejecución**.
Fecha de cierre: **Pendiente de ejecución**.

## 6. Evidencia ejecutada contra el entorno real

Fecha: **2026-11-29**. Las respuestas se obtuvieron con el script temporal
`E:\UnityTemp\opencode\pilot-api.mjs` (credenciales leídas desde
`local.properties`, sin imprimir secretos) y se verificaron en el navegador del
dashboard local `http://127.0.0.1:5173`.

### 6.1 P-01 — sesiones por rol (API)

| Cuenta | Login Firebase | `POST /functions/v1/dashboard {action:"session"}` |
| --- | --- | --- |
| `admin@mikarga.bo` | 200 | 200, `role=admin` |
| `logistica@mikarga.bo` | 200 | 200, `role=logistics` |
| `juan.quispe@mikarga.bo` | 200 | 403, `forbidden` |
| `sopocachi@mikarga.bo` | 200 | 403, `forbidden` |
| `jramirez@mikarga.bo` | 400 `INVALID_LOGIN_CREDENTIALS` | no ejecutado |
| `carlos.mamani@mikarga.bo` | 400 `INVALID_LOGIN_CREDENTIALS` | no ejecutado |

`POST /admin-users {action:"list"}` con token de `admin` devolvió 200 y solo
cinco perfiles: `admin`, `jquispe`, `logistica`, `maria` y
`tienda_sopocachi`. `jramirez` y `cmamani` no existen en `public.users`, por lo
que no se eliminó nada: se descartaron y R2/R3 quedan pendientes de conductor.

Antes del deploy, la prueba web con `admin@mikarga.bo` llegó a
`No se pudo iniciar el panel` / `Failed to send a request to the Edge Function`
y la preflight directa devolvió 405 sin cabeceras CORS (H-01).

Tras desplegar `ad722ca` en producción:

- Preflight `OPTIONS` desde `http://127.0.0.1:5173` → **204**,
  `Access-Control-Allow-Origin: http://127.0.0.1:5173`,
  `Access-Control-Allow-Methods: POST, OPTIONS`, `Vary: Origin`.
- Login web de `admin@mikarga.bo` → panel con `Administrador MiKarga · ADMIN`.
- Login web de `logistica@mikarga.bo` → panel con `Logistica PIL Andina · LOGISTICS`.

P-01 queda **Ejecutado**. Los errores CORS antiguos quedaron en la consola con
timestamp anterior al deploy; no se generaron nuevos.

### 6.2 P-21 — health

- `GET /functions/v1/health` → **200**, cuerpo
  `{"status":"ok","time":"2026-11-30T00:18:58.277Z"}`, 304 ms (medición previa:
  215 ms).
- `POST /functions/v1/health` → **405**, cabecera `Allow: GET, HEAD`.

### 6.3 P-23 — RLS y Storage

- `GET /rest/v1/users?select=id,role&limit=1` solo con `apikey` anónima → **200**
  con cuerpo `[]`: sin filas visibles para `anon`.
- `POST /storage/v1/object/list/evidences` con token de logística → **200** con
  cuerpo `[]`.
- `GET /storage/v1/bucket/evidences` con token de logística → **400**
  `{"statusCode":"404","error":"Bucket not found","code":"NoSuchBucket"}`.
  Este resultado contradice el listado de objetos, por lo que no se marca como
  verificado (H-03).
- No se encontró `service_role` en el bundle ni en la configuración pública del
  dashboard; la comprobación definitiva queda pendiente del cierre de P-23.

### 6.4 P-17 a P-20 — API del dashboard

Script temporal: `E:\UnityTemp\opencode\pilot-dashboard-api.mjs`. Rango usado:
`2026-11-01T00:00:00Z` a `2026-12-01T00:00:00Z`. Todas las llamadas usaron
tokens Firebase reales y devolvieron HTTP 200.

| Acción | Resultado |
| --- | --- |
| `fleet` (admin) | `drivers: []`, `totals: {active:1, available:2, outOfService:0}`. No hay conductores que cumplan los filtros actuales de recorrido activo; no se concluye fallo sin revisar el estado de la carga. |
| `deliveries` (admin y logística) | 1 fila: `13b9c6d0-a6f4-4fbe-87e8-d00c10ae2c04`, `pending`, tienda Sopocachi, conductor `maria`, carga/ruta `car-1795993063749-2`. |
| `deliveryDetail` | 200 para esa entrega; `items: []`, `incidents: []`, `evidenceUrl`/`signatureUrl` `null`. |
| `reportSummary` | `total=1`, `pending=1`, `distanceKm=12.4`, `durationMinutes=0`. |
| `reportPeriods` (`bucket=day`) | Un periodo `2026-11-29` con los mismos totales. |
| `driverPerformance` | Un conductor (`maria`) con `total=1`, `completionRate=0`. |

Estas respuestas son evidencia de backend real, no de interfaz: no sustituyen
la comprobación visual de mapa, filtros, cambio de granularidad ni exportación
CSV. Esa comprobación visual se registró en §6.5.

### 6.5 P-17 a P-20 — interfaz del dashboard

Con sesión de `logistica` en `http://127.0.0.1:5173`:

- **Flota**: la vista muestra `EN RUTA 1`, `DISPONIBLES 2`,
  `FUERA DE SERVICIO 0` y `No hay conductores activos / No se registran
  posiciones para el filtro actual`. No hay marcadores porque el RPC devolvió
  `drivers: []`; P-17 sigue **Parcial**.
- **Entregas**: la vista carga los filtros de fecha, estado, tienda y conductor
  y muestra la fila `13b9c6d0-...` con estado `Pendiente`. No existe aún una R2
  parcial con incidencias; P-18 sigue **Parcial**.
- **Reportes**: con el rango por defecto (`2026-10-31` a `2026-11-29`) la UI
  mostraba ceros porque la entrega real fue creada el `2026-11-29T23:42Z`. Al
  ajustar `Hasta` a `2026-11-30`, la UI mostró `TOTAL ENTREGAS 1`,
  `PENDIENTES 1`, `DISTANCIA 12,4 km` y la fila de `maria`.
- Al cambiar **Agrupar por** de `Día` a `Semana`, el periodo pasó de `11-29` a
  `11-23`, confirmando el recálculo de granularidad.
- **Exportar CSV** descargó
  `reporte-conductores_2026-10-31_2026-11-30.csv` (175 bytes) con la misma fila
  y los mismos totales visibles en la tabla. P-20 queda **Ejecutado**.

### 6.6 Trazado del mapa en la app (H-05)

El usuario del piloto reportó que el recorrido aparece como una línea recta
hacia la tienda, sin calles ni desvíos. Revisión del código:

- `RutaRepositoryImpl.aDominio()` y `RutaCacheDto.aDominio()` construyen
  `trazado = planta + paradas`.
- `RemoteRoutingServiceImpl.aDominio()` hace lo mismo a partir de las paradas
  devueltas por el backend.
- `MapaRuta.kt` dibuja `ruta.trazado` con `Polyline`; no hay consumo de
  Directions/Routes API en el flavor `full`.
- `docs/SIMULADO.md` describe la polilinea directa como comportamiento del
  modo `demo` y deja Directions/Distance Matrix para el modo real.

Prueba de las claves disponibles sin imprimir secretos:

- Directions API legada con `MAPS_API_KEY`: HTTP 200, `REQUEST_DENIED`,
  `LegacyApiNotActivatedMapError`.
- Routes API v2 con `MAPS_API_KEY`: HTTP 403, `Permission denied on the
  service`.
- Routes API v2 con `FIREBASE_API_KEY`: HTTP 403, `Permission denied on the
  service`.
- Geocoding API con ambas claves: HTTP 200, `REQUEST_DENIED`, `This API is not
  activated on your API project`.

La última prueba indica que el problema no es solo Routes API: Google dice que
los servicios de Maps no están activados para el proyecto que posee esas claves.
Por tanto no es un fallo de render del mapa: falta la fuente de geometría vial.

Se implementó `GET /routes/geometry` en la Edge Function `routes`: usa
`GOOGLE_MAPS_SERVER_KEY`, decodifica la polilinea de Routes API v2 y devuelve
`available=false` con planta + paradas cuando la API no responde. La app pide
esa geometría al leer una ruta, la guarda en Room y el tramo hacia la siguiente
parada sigue los vértices de la polilinea; sin red conserva el último trazado.

Verificación local: 104/104 pruebas Deno y 277/277 pruebas `fullDebug` OK,
`ktlintCheck`, `detekt` y `assembleFullDebug` OK. Se desplegó `routes` en producción con `--no-verify-jwt --yes`. La llamada real
a `GET /routes/geometry?route_id=car-1795993063749-2`, con token de `logistica`,
devolvió HTTP 200 pero `available=false`, `fallback=true` y solo dos puntos
(planta y tienda). Por tanto Google sigue denegando Routes API v2.

Tras confirmar el usuario que Routes API estaba habilitada, se actualizó
`GOOGLE_MAPS_SERVER_KEY` y se esperó la propagación. La llamada siguió en
`fallback=true`. Para identificar la causa se añadió el campo `diagnostico` a la
respuesta, se ejecutaron 105/105 pruebas Deno y se desplegó `routes` de nuevo.
El resultado real fue:

```json
{
  "available": false,
  "fallback": true,
  "points": 2,
  "diagnostico": "google_403: The caller does not have permission"
}
```

El mensaje cambió respecto a las claves anteriores (`Permission denied on the
service`), lo que confirma que el backend ya usa la clave nueva. El usuario
verificó que la clave `api routes` tiene seleccionadas **Geocoding API** y
**Routes API**, y que **Application restrictions = Ninguno**. La causa restante
fue la facturación de Google Cloud, que el usuario reportó como fallida.

Como alternativa sin facturación ni secretos se añadió OSRM (OpenStreetMap)
como segundo proveedor de geometría. El flujo es: Google Routes API v2 primero;
si falla, OSRM; y solo si ambos fallan, línea recta. Se ejecutaron 109/109
pruebas Deno, `deno fmt --check`, `deno lint` y el despliegue de `routes` en
producción con `--no-verify-jwt --yes`.

La llamada real final a
`GET /routes/geometry?route_id=car-1795993063749-2`, con token de `logistica`,
devolvió:

```json
{
  "available": true,
  "fallback": false,
  "points": 239,
  "distanceMeters": 4087.2,
  "durationSeconds": 356.7,
  "source": "osrm_demo",
  "diagnostico": null
}
```

El APK `fullDebug` se recompiló correctamente y el usuario del piloto confirmó
visualmente que la app abre y marca las rutas por calles de forma adecuada.
H-05 queda **Resuelto**: geometría vial verificada en backend y en dispositivo.

### 6.7 Recorrido completo, GPS real y simulaciones plegables

Solicitud del piloto: abrir la ruta completa en Google Maps, marcar la posición
real del celular y dejar las simulaciones ocultas en `full` / plegables en
`demo`.

Cambios verificados por código y unit tests:

- `UbicacionDispositivo` expone `esReal`, `observar()` y `ultimaConocida()`.
  En `full`, `UbicacionDispositivoImpl` usa `FusedLocationProviderClient` con
  `PRIORITY_HIGH_ACCURACY`, intervalo de 2 s y descarte de lecturas con
  precisión mayor a 50 m; si no hay permiso o última posición válida, el
  ViewModel conserva la planta. En `demo`, `UbicacionDemo` no lee GPS y el
  simulador sigue moviendo el vehículo.
- El envío de posiciones al backend no cambió: `RastreoGpsService` continúa
  compartiendo cada 30 s durante un recorrido activo. El proveedor nuevo solo
  alimenta el marcador local y la URI de navegación.
- `NavegacionService.uriGoogleMaps(ruta, origen)` construye
  `https://www.google.com/maps/dir/?api=1&travelmode=driving&origin=...&waypoints=...&destination=...&destination_name=...`
  con todas las paradas pendientes como waypoints y la última como destino.
  `RecorridoViewModel.uriRutaCompleta()` usa la posición real actual como
  origen y `RecorridoScreen` la pasa al botón **Abrir en Google Maps**.
- `RecorridoViewModel` sustituye el bucle simulado por la suscripción al flujo
  del GPS cuando `esReal`, cancela ambos `Job` en `onCleared()` y mantiene la
  detección de entrega por proximidad.
- `MapaRuta` rotula el marcador local como **Mi ubicación (GPS)** con icono
  azul. `SimuladorMenu` solo se compone en `demo`, como un botón compacto
  **Simulación** con desvío, tráfico, conexión, alternativa y velocidades
  x1/x5/x10 dentro del menú; en `full` no aparece, igual que la nota de
  tráfico/alternativa.

Evidencia local del 2026-11-30, usando solo `fullDebug`:

- `ktlintCheck`, `detekt`, `testFullDebugUnitTest`, `assembleFullDebug` y
  `jacocoFullDebugUnitTestCoverageVerification`: **BUILD SUCCESSFUL**.
- 59 suites / **287 tests**, 0 fallos, 0 errores, 0 omitidos.
- Cobertura obligatoria `domain` + `data` en `fullDebug`: **80.11 %**
  (15.530/19.387 instrucciones). Se añadieron pruebas de
  `RegistrarIncidenciaUseCase`, `GestorTokensPushImpl` y del detector de
  desvíos para mantener el umbral.
- APK generado: `app/build/outputs/apk/full/debug/app-full-debug.apk`
  (26.127.205 bytes, 2026-11-30 11:18:56).

No se ejecutó `demoDebug`. `adb devices` no devolvió dispositivos, por lo que
la comprobación visual de este cambio específico queda **Pendiente**: al
conectar `RZ8R90Z44XE` debe instalarse el APK `fullDebug` y verificarse el
marcador GPS real, la ruta completa en Maps y la ausencia de simulaciones en
`full`. El panel plegable de `demo` tampoco fue verificado visualmente.

### 6.8 Aviso repetido de ruta recalculada por desvío

El piloto informó avisos continuos con motivo **desvío del vehículo**. Causa:
`DetectorCambiosRelevantes` devolvía `DESVIO` en cada lectura posterior al
primero porque `EstadoDeteccion.posicionesFueraRutaConsecutivas` seguía en 2;
`RastreoGpsService` reutilizaba ese estado y `RegistrarPosicionUseCase`
recalculaba y notificaba en cada muestra del GPS.

Corrección: `EstadoDeteccion` incorpora `desvioActivo`. El detector emite
`DESVIO` solo en la transición (dos posiciones consecutivas fuera de ruta) y
mantiene el aviso bloqueado mientras el vehículo permanezca fuera. El estado se
libera al volver a estar dentro de los 300 m, permitiendo un episodio nuevo.
Las incidencias graves y los cambios de carga siguen notificándose de inmediato.

Evidencia `fullDebug` del 2026-11-30: 59 suites / **287 tests**, 0 fallos;
cobertura **80.11 %**; `ktlintCheck`, `detekt`, `assembleFullDebug` y
`jacocoFullDebugUnitTestCoverageVerification` **BUILD SUCCESSFUL**. Se añadieron
pruebas en `MotorRutasTest` y `RutaRemoteUseCasesTest` que verifican un solo
recalculo y una sola notificación para un desvío continuo, y un nuevo aviso
después de reingresar a la ruta. Falta la comprobación en el dispositivo al
conectar `RZ8R90Z44XE`.
