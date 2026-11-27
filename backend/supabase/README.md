# Backend Supabase - MiKarga

Backend de MiKarga sobre Supabase: PostgreSQL con RLS, Storage privado y (mas
adelante) Edge Functions en TypeScript/Deno.

```text
backend/supabase/
├── config.jsonc   # Configuracion de la CLI (project_id: mikarga)
├── migrations/    # Migraciones SQL versionadas
├── seed.sql       # Datos simulados de desarrollo
├── tests/         # Pruebas SQL verificables (RLS y reglas de negocio)
├── dev/           # Verificacion local sin Docker
└── functions/     # Edge Functions (pendiente)
```

## Estado actual (Fase 1 - base de datos)

Implementado:

- 11 migraciones: enums, tablas, indices, reglas de negocio, RLS, Storage.
- RLS en las 16 tablas con politicas por rol (`admin`, `logistics`, `driver`,
  `store`).
- Bucket privado `evidences` con politicas por rol.
- `seed.sql` con 10 usuarios, 5 tiendas, 8 productos lacteos y 3 vehiculos.
- Pruebas SQL de RLS y de reglas de negocio (48 aserciones).

Modelo detallado: [`docs/modelo-datos.md`](../../docs/modelo-datos.md).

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
