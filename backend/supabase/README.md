# Backend Supabase - MiKarga

Backend de MiKarga sobre Supabase: PostgreSQL con RLS, Storage privado y Edge
Functions en TypeScript/Deno.

```text
backend/supabase/
├── config.jsonc   # Configuracion de la CLI (project_id: mikarga)
├── migrations/    # Migraciones SQL versionadas
├── seed.sql       # Datos simulados de desarrollo
├── tests/         # Pruebas SQL verificables (RLS y reglas de negocio)
├── functions/     # Edge Functions (auth, rutas, posiciones, entregas, dashboard, health)
├── dev/           # Verificacion local sin Docker
└── functions/tests/ # Pruebas Deno de las Edge Functions
```

## Estado actual

### Fase 1 - base de datos

Implementado:

- 11 migraciones: enums, tablas, indices, reglas de negocio, RLS, Storage.
- RLS en las 16 tablas con politicas por rol (`admin`, `logistics`, `driver`,
  `store`).
- Bucket privado `evidences` con politicas por rol.
- `seed.sql` con 10 usuarios, 5 tiendas, 8 productos lacteos y 3 vehiculos.
- Pruebas SQL de RLS y de reglas de negocio (48 aserciones).

Modelo detallado: [`docs/modelo-datos.md`](../../docs/modelo-datos.md).

### Fase 2 - autenticacion y roles

- `resolve-username`: convierte nombre de usuario en correo (respuesta generica
  si no existe) para permitir el login sin exponer cuentas.
- `admin-users`: listar, crear, editar, activar y desactivar usuarios. Valida el
  ID token de Firebase y exige rol `admin` activo en `public.users`.
- Las funciones usan la Identity Toolkit Admin REST API con una cuenta de
  servicio (no el SDK de Node, incompatible con Deno Edge Functions).
- Pruebas Deno con dependencias inyectadas (20 casos).

Detalle de contratos, secretos, configuracion de Firebase/Supabase y prueba
manual: [`docs/autenticacion-roles.md`](../../docs/autenticacion-roles.md).

### Fases B2 a B4

- B1: alineacion del dominio, cargas activas unicas y transiciones de carga.
- B2: RPC de aprobacion de pedidos, asignacion de carga y calculo de ruta con
  Vecino Mas Cercano; flujo del conductor y confirmacion de la tienda.
- B3: idempotencia de posiciones, cache de matriz de distancias y recalculo
  atomico de paradas pendientes.
- B4: sincronizacion idempotente de entregas, cierre automatico de carga,
  evidencias, incidencias y notificaciones push.

### Fase B5 - dashboard web

- RPC `b5_dashboard_*` con agregaciones deterministas y indices de apoyo;
  solo `service_role` puede ejecutarlos y validan de forma explicita que el uid
  verificado por la Edge Function tenga perfil activo de `admin`/`logistics`.
- `dashboard`: unico POST con `action` (`session`, `fleet`, `deliveries`,
  `deliveryDetail`, `reportSummary`, `reportPeriods`, `driverPerformance`),
  URLs firmadas de `evidences` con TTL de 3600 s y sobre de error uniforme.
- `health`: GET/HEAD sin autenticacion que responde `{"status":"ok","time":...}`.
- Pruebas Deno con dependencias inyectadas y prueba SQL transaccional.

## Migraciones

| Archivo | Contenido |
| --- | --- |
| `20261126100000_create_enums.sql` | Enums del dominio |
| `20261126100100_create_reference_tables.sql` | `stores`, `users`, `products` |
| `20261126100200_create_fleet_and_orders.sql` | `vehicles`, `loads`, `orders`, `order_items` |
| `20261126100300_create_routes.sql` | `routes`, `route_stops` |
| `20261126100400_create_deliveries.sql` | `deliveries`, `delivery_items`, `incidents` |
| `20261126100500_create_tracking_and_audit.sql` | Posiciones, recalculos, tokens, auditoria |
| `20261126100600_create_indexes.sql` | Indices requeridos y de apoyo |
| `20261126100700_create_business_rules.sql` | Carga activa unica y capacidad |
| `20261126100800_enable_rls_and_helpers.sql` | `current_uid`, `current_role`, RLS |
| `20261126100900_create_policies.sql` | Politicas RLS por rol |
| `20261126101000_create_storage_bucket.sql` | Bucket `evidences` y politicas |
| `20261128100000_align_domain_and_business_rules.sql` | B1: enums, external_id y reglas de carga |
| `20261128110000_b2_business_rpcs.sql` | B2: RPC de pedidos, cargas y rutas |
| `20261128120000_b2_driver_flow.sql` | B2: flujo del conductor y confirmacion |
| `20261128130000_b3_route_sync.sql` | B3: posiciones, cache y recalculo atomico |
| `20261128140000_b4_delivery_sync.sql` | B4: entregas, evidencias y notificaciones |
| `20261128150000_b5_dashboard_queries.sql` | B5: indices y RPC agregados del dashboard |

## Comandos

Requiere **Docker Desktop** (o Podman) en PATH para el stack local de Supabase.

```bash
cd backend

supabase start
supabase db reset        # aplica migraciones + seed.sql
supabase test db         # ejecuta tests/*.sql
supabase stop
```

Si se cambia una migracion ya aplicada, crear una nueva migracion correctiva en
lugar de editar la existente.

### Edge Functions

Requiere Deno 2. Los secretos y la configuracion de Firebase/Supabase se
describen en [`docs/autenticacion-roles.md`](../../docs/autenticacion-roles.md).

```bash
cd backend/supabase/functions
deno test
deno check */index.ts
deno fmt --check
deno lint

# Despliegue (config.jsonc ya fija verify_jwt = false)
supabase functions deploy resolve-username --no-verify-jwt
supabase functions deploy admin-users --no-verify-jwt
supabase functions deploy positions --no-verify-jwt
supabase functions deploy routes --no-verify-jwt
supabase functions deploy deliveries --no-verify-jwt
supabase functions deploy notifications --no-verify-jwt
supabase functions deploy dashboard --no-verify-jwt
supabase functions deploy health --no-verify-jwt
```

| Funcion | Autenticacion | Descripcion |
| --- | --- | --- |
| `resolve-username` | publica | Nombre de usuario -> correo (404 generico) |
| `admin-users` | Firebase ID token + rol `admin` activo | Listar, crear, editar y activar/desactivar usuarios |
| `positions` | Firebase ID token + rol `driver` activo | Posiciones GPS idempotentes del propio conductor |
| `routes` | Firebase ID token + roles `admin`/`logistics`/`driver` | Optimizar, recalcular y buscar alternativas |
| `deliveries` | Firebase ID token por accion | Sincronizar entregas, incidencias, historial y supervision |
| `notifications` | Secreto interno | Enviar el buzon de notificaciones via FCM |
| `dashboard` | Firebase ID token + rol `admin`/`logistics` activo | Sesion, flota, entregas, detalle y reportes del dashboard web |
| `health` | publica | GET/HEAD `/health` con estado y hora ISO |

`admin-users` escribe en `audit_log`, crea la cuenta de Firebase antes de la fila
en `users` y revierte si alguna parte falla. Un admin no puede desactivarse a si
mismo. `dashboard` llama a los RPC `b5_dashboard_*` con service role y firma las
rutas privadas del bucket `evidences` por 3600 s; los errores usan siempre
`{ error: { code, message } }`.

### Comandos de verificacion locales

En este equipo no hay CLI de Supabase instalada; se usa el binario de Deno y un
harness de PostgreSQL local en el puerto 5433:

```powershell
$deno = "E:\UnityTemp\opencode\deno-cli\node_modules\@deno\win32-x64\deno.exe"
Push-Location backend\supabase\functions
& $deno fmt --check
& $deno lint
& $deno check dashboard/index.ts health/index.ts tests/dashboard_test.ts tests/health_test.ts
& $deno test
Pop-Location

node E:\UnityTemp\opencode\pgcheck\run_checks_temp.js
```

El harness aplica `dev/local_bootstrap.sql`, las migraciones, `seed.sql` y todos
los `tests/*.sql` en una base descartable e imprime `PASS` por asercion.

### Verificacion sin Docker

Este equipo no tiene Docker/Podman ni WSL operativo, por lo que
`supabase start` falla con:

```text
DockerLifecycleInspectError: docker: command not found (podman also not found)
```

Como alternativa reproducible se incluye `dev/run_local_checks.ps1`, que usa un
PostgreSQL local y aplica un bootstrap compatible con Supabase
(`anon`/`authenticated`, `auth.jwt()`, tablas minimas de `storage`), las
migraciones, el seed y las pruebas:

```powershell
./supabase/dev/run_local_checks.ps1
# opcional: -Port 5433 -PgUser postgres -PgPassword 123456 -PgBin "D:\PostgreSQL\18\bin"
```

El bootstrap es **solo para desarrollo local**; no se aplica en Supabase, que ya
provee roles, `auth` y `storage`.

## Reglas

- Toda tabla nueva debe tener **RLS habilitado** y politicas explicitas por rol.
- SQL en `snake_case`.
- Una migracion por cambio; **nunca** editar una migracion ya aplicada.
- TypeScript estricto, sin `any`.
- La clave de Google Maps de servidor vive **solo** en las Edge Functions.
- Los secretos se configuran como variables de entorno de Supabase, nunca en el
  repo.

## Convencion de nombres

```text
migrations/20260101000000_create_pedidos.sql
functions/optimizar-ruta/index.ts
tests/rls_pedidos.test.sql
```
