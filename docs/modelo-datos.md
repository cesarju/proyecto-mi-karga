# Modelo de datos - MiKarga

Documento de referencia del esquema PostgreSQL de MiKarga (Fase 1).
Fuente de verdad: `backend/supabase/migrations/`.

- Motor: PostgreSQL 15+ (Supabase).
- Claves primarias: `uuid` con `gen_random_uuid()`, salvo `users.id`, que es el
  `uid` de Firebase Auth (`text`).
- Marcas de tiempo: `timestamptz` (siempre con zona horaria).
- Nombres en `snake_case`; enums en ingles para mantener el contrato con la app.
- Todas las tablas tienen **Row Level Security** habilitado.

## 1. Diagrama de relaciones

```text
stores 1---* users (store_id, solo rol store)
stores 1---* orders 1---* order_items *---1 products
stores 1---* route_stops

users(driver) 1---* loads *---1 vehicles
loads 1---* orders
loads 1---* routes 1---* route_stops 1---1 deliveries 1---* delivery_items
order_items 1---* delivery_items

routes 1---* incidents *---1 users(driver)
routes 1---* vehicle_positions
routes 1---* route_updates

users 1---* device_tokens
users 1---* audit_log
```

## 2. Enums

| Enum | Valores |
| --- | --- |
| `user_role` | `admin`, `logistics`, `driver`, `store` |
| `store_type` | `store`, `supermarket`, `distributor` |
| `order_status` | `requested`, `approved`, `loaded`, `delivered`, `partial`, `cancelled` |
| `vehicle_status` | `available`, `assigned`, `out_of_service` |
| `load_status` | `pending`, `prepared`, `assigned`, `in_transit`, `completed`, `cancelled` |
| `route_status` | `planned`, `in_progress`, `completed`, `cancelled` |
| `stop_status` | `pending`, `arrived`, `completed`, `failed`, `skipped` |
| `delivery_status` | `completed`, `partial`, `failed` |
| `incident_severity` | `low`, `medium`, `high` |

`incidents.type` es `text` libre (traffic, breakdown, ...) porque el enunciado no
fija un catalogo cerrado.

## 3. Tablas

### Referencia

| Tabla | Columnas principales | Notas |
| --- | --- | --- |
| `stores` | `id`, `name`, `type`, `address`, `lat`, `lng`, `active`, `created_at` | `lat`/`lng` con `check` de rango. |
| `users` | `id` (text, uid Firebase), `name`, `username` (unique), `email` (unique), `role`, `store_id`, `active`, `created_at` | `store_id` FK nullable a `stores`, `on delete set null`. |
| `products` | `id`, `name`, `category`, `unit`, `weight_kg`, `active`, `created_at` | `weight_kg > 0`, `numeric(10,3)`. |

### Flota y pedidos

| Tabla | Columnas principales | Notas |
| --- | --- | --- |
| `vehicles` | `id`, `plate` (unique), `model`, `capacity_kg`, `features text[]`, `status`, `created_at` | `capacity_kg > 0`. |
| `loads` | `id`, `vehicle_id`, `driver_id`, `status`, `created_at` | FK a `vehicles` y `users`. |
| `orders` | `id`, `store_id`, `load_id`, `status`, `requested_by`, `approved_by`, `created_at` | `load_id` nullable, `on delete set null`; `approved_by` nullable. |
| `order_items` | `id`, `order_id`, `product_id`, `qty`, `created_at` | `qty > 0`; `unique(order_id, product_id)`; `on delete cascade`. |

### Rutas y entregas

| Tabla | Columnas principales | Notas |
| --- | --- | --- |
| `routes` | `id`, `load_id`, `status`, `version`, `total_km`, `started_at`, `finished_at`, `created_at` | `version > 0`; `finished_at >= started_at`. |
| `route_stops` | `id`, `route_id`, `store_id`, `seq`, `eta`, `status`, `created_at` | `seq > 0`; `unique(route_id, seq)`. |
| `deliveries` | `id`, `route_stop_id`, `status`, `evidence_url`, `signature_url`, `received_by`, `created_at` | Una entrega por parada: `unique(route_stop_id)`. |
| `delivery_items` | `id`, `delivery_id`, `order_item_id`, `qty_delivered`, `qty_pending`, `created_at` | Cantidades `>= 0`; `unique(delivery_id, order_item_id)`. |
| `incidents` | `id`, `route_id`, `delivery_id`, `driver_id`, `type`, `severity`, `description`, `created_at` | `delivery_id` nullable, `on delete set null`. |

### Seguimiento y soporte

| Tabla | Columnas principales | Notas |
| --- | --- | --- |
| `vehicle_positions` | `id`, `route_id`, `driver_id`, `lat`, `lng`, `speed`, `recorded_at`, `received_at`, `client_id` | `client_id` unique para insercion idempotente. |
| `route_updates` | `id`, `route_id`, `reason`, `new_version`, `calc_ms`, `created_at` | Auditoria de recalculos y su duracion. |
| `device_tokens` | `id`, `user_id`, `fcm_token` (unique), `created_at` | Un token FCM pertenece a un usuario. |
| `audit_log` | `id`, `user_id`, `action`, `entity`, `created_at` | `user_id` nullable, `on delete set null`. |

## 4. Indices

Requeridos por el enunciado:

```sql
vehicle_positions (route_id, recorded_at desc)
routes            (load_id, status)
orders            (store_id, status)
loads             (driver_id, status)
```

Adicionales para llaves foraneas y consultas operativas: `orders(load_id)`,
`order_items(order_id)`, `order_items(product_id)`, `loads(vehicle_id)`,
`route_stops(route_id)`, `route_stops(store_id)`,
`deliveries(route_stop_id)`, `delivery_items(delivery_id)`,
`delivery_items(order_item_id)`, `incidents(route_id)`, `incidents(driver_id)`,
`route_updates(route_id)`, `device_tokens(user_id)`.

## 5. Reglas de negocio en base de datos

### 5.1 Una carga activa por vehiculo y por conductor

Indices unicos parciales sobre las cargas activas (`assigned`, `in_transit`):

```sql
create unique index loads_unique_active_vehicle_idx
    on public.loads (vehicle_id)
    where status in ('assigned', 'in_transit');

create unique index loads_unique_active_driver_idx
    on public.loads (driver_id)
    where status in ('assigned', 'in_transit');
```

Al pasar una carga a `completed` o `cancelled`, el vehiculo y el conductor
quedan libres y admiten una nueva carga activa.

### 5.2 Capacidad del vehiculo

El peso de una carga es la suma de `order_items.qty * products.weight_kg` de los
pedidos asignados a esa carga. `check_load_capacity(load_id)` compara ese total
con `vehicles.capacity_kg` y lanza `check_violation` (SQLSTATE `23514`) si lo
excede. Se ejecuta mediante triggers `after insert or update` en:

- `orders` (cambio de `load_id`),
- `order_items` (cambio de `order_id`, `product_id` o `qty`),
- `loads` (cambio de `vehicle_id`).

El calculo toma un `pg_advisory_xact_lock` por carga para evitar carreras entre
escrituras concurrentes. Las funciones internas tienen `execute` revocado para
`public`/roles de API: solo se invocan desde los triggers.

### 5.3 Otras restricciones declarativas

- `products.weight_kg > 0`, `vehicles.capacity_kg > 0`, `order_items.qty > 0`.
- `delivery_items.qty_delivered >= 0` y `qty_pending >= 0`.
- `route_stops.seq > 0`, `routes.version > 0`, `routes.total_km >= 0`.
- `routes.finished_at >= started_at` cuando ambas existen.
- Una sola `deliveries` por `route_stop`.
- `username`, `email`, `plate`, `fcm_token` y `client_id` unicos.

## 6. Seguridad: funciones auxiliares

| Funcion | Devuelve | Uso |
| --- | --- | --- |
| `current_uid()` | `auth.jwt() ->> 'sub'` | uid del usuario autenticado. |
| `current_role()` | `user_role` del usuario activo | rol de negocio (`admin`, `logistics`, `driver`, `store`). |
| `current_store_id()` | `uuid` | tienda asociada al usuario `store`. |

`current_role()` y `current_store_id()` son `security definer` para poder leer
`users` sin recursion de RLS. `current_uid()` es `stable` y no privilegiada.

## 7. Matriz de RLS

Leyenda: **R** = `select`, **C** = `insert`, **U** = `update`, **D** = `delete`,
**--** = sin acceso.

| Tabla | admin | logistics | driver | store |
| --- | --- | --- | --- | --- |
| `users` | CRUD | R | R (propio) | R (propio) |
| `stores` | CRUD | R | R (tiendas de sus paradas) | R (su tienda) |
| `products` | CRUD | R | R (productos de sus pedidos) | R (activos) |
| `vehicles` | CRUD | R | -- | -- |
| `orders` | R | CRUD | R (pedidos de sus cargas) | R (propios), C (`requested`), U (confirmar recepcion) |
| `order_items` | R | CRUD | R (de sus pedidos) | R (de sus pedidos), C/U/D (pedido `requested`) |
| `loads` | R | CRUD | R (propias) | -- |
| `load_events` | R | R | R (de sus cargas) | -- |
| `routes` | R | CRUD | R (de sus cargas) | -- |
| `route_stops` | R | CRUD | R (de sus rutas) | R (sus paradas) |
| `deliveries` | R | R | R/C/U (sus rutas) | R (de sus pedidos) |
| `delivery_items` | R | R | R/C/U (sus entregas) | R (de sus pedidos) |
| `incidents` | R | R | R/C (sus rutas) | -- |
| `vehicle_positions` | R | R | R/C (sus rutas) | -- |
| `route_updates` | R | R/C | R (sus rutas) | -- |
| `device_tokens` | R | -- | CRUD (propios) | CRUD (propios) |
| `audit_log` | R | -- | -- | -- |

Notas:

- El rol `anon` no tiene politicas: no ve ninguna fila.
- La tienda solo puede confirmar recepcion cambiando el estado de su pedido a
  `delivered` o `partial`; no puede aprobarlo ni reasignarlo.
- El conductor solo escribe posiciones, entregas, `delivery_items` e
  incidencias ligadas a rutas cuya carga le pertenece.
- `device_tokens` permite a cualquier usuario autenticado gestionar sus propios
  tokens (necesario para FCM), y el admin los lee.

## 8. Storage

Bucket privado **`evidences`** (`public = false`).

Convencion de ruta: `<delivery_id>/<archivo>`.

| Operacion | Quien | Condicion |
| --- | --- | --- |
| `insert` | driver | `foldername(name)[1]` es una entrega de una ruta suya |
| `select` | driver | misma condicion (su propia evidencia) |
| `select` | admin, logistics | cualquier objeto del bucket |
| `select` | store | entregas de sus pedidos |

Las politicas viven en `storage.objects` y usan `current_role()` y
`current_uid()`.

## 9. Seed

`backend/supabase/seed.sql` carga datos simulados deterministicos:

- 1 admin, 1 logistica, 3 conductores y 3 usuarios de tienda (8 usuarios).
- 5 tiendas/supermercados/distribuidores en La Paz y El Alto con coordenadas
  aproximadas reales (Sopocachi, Miraflores, San Pedro, Ciudad Satelite, Rio
  Seco).
- 8 productos lacteos (leche, yogurt, queso, mantequilla, crema) con `weight_kg`
  y `price_bs`; la crema esta inactiva como en el prototipo demo.
- 3 vehiculos con capacidades de 1500, 2500 y 3500 kg.
- 3 pedidos (`ped-demo-001..003`), 3 cargas activas (`car-demo-supervision-1..3`)
  y sus 3 rutas con 9 paradas, reproduciendo los datos de supervision del demo.

Los `id` son fijos (`1000...`, `2000...`, `3000...`, `7000...`) para que las
pruebas y los clientes puedan referenciarlos. Los identificadores legibles del
prototipo se conservan en `external_id`. Los `uid` de usuarios son simulados
(`uid_admin_001`, `uid_driver_001`, ...); en produccion los genera Firebase Auth.

## 10. Pruebas

`backend/supabase/tests/` contiene scripts SQL verificables (sin pgTAP, porque
la CLI local no incluye la extension). Cada script abre una transaccion, ejecuta
aserciones con `assert_true` / `assert_throws` y termina en `rollback`.

- `01_rls_test.sql`: RLS por rol (admin, anon, logistics, driver, store),
  incluyendo accesos permitidos y denegados.
- `02_business_rules_test.sql`: rechazo de carga sobrecapacidad (al asignar
  pedido, agregar items, subir el peso del producto o bajar la capacidad del
  vehiculo), rechazo de dos cargas activas por vehiculo o conductor —incluye
  `pending` y `prepared`—, transiciones validas de `load_status` e historial.

Salida esperada: 59 lineas `PASS` (44 de RLS y 15 de reglas de negocio) y ninguna
`ASSERT FAILED`.

### Ejecucion

Con Docker disponible (flujo oficial):

```bash
cd backend
supabase start
supabase db reset      # aplica migraciones + seed.sql
supabase test db       # ejecuta tests/*.sql
```

Sin Docker (verificacion local equivalente):

```powershell
./supabase/dev/run_local_checks.ps1
```

El script recrea `mikarga_local` en el PostgreSQL local, aplica
`dev/local_bootstrap.sql` (roles `anon`/`authenticated`, `auth.jwt()` y tablas
minimas de `storage`), las migraciones, el seed y las pruebas.
