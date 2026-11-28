# Rollback - MiKarga (FASE B5)

Procedimiento para revertir un despliegue de Android, Supabase, dashboard o
Firebase App Distribution. La decisión la toma el responsable de release con
evidencia; **no se borran tags**, no se fuerza `main` y no se editan migraciones
ya aplicadas.

## 1. Criterios de decisión

| Señal | Criterio | Acción inicial |
| --- | --- | --- |
| `health` | Dos fallos consecutivos o respuesta > 3 s | Redeploy de la última versión conocida de `health`/functions |
| Seguridad | RLS desactivado, filtrado de roles o exposición de evidencia | Bloquear el dashboard y revertir functions/migración correctiva de inmediato |
| Datos | Duplicados, pérdida de entregas o posiciones incoherentes | Detener sync, preservar datos y evaluar PITR con el responsable de base de datos |
| Recálculo | p95 > 5 s sostenido o rutas desordenadas | Volver a la versión anterior de `routes` y RPCs B3 |
| Android | Crash nuevo en producción o flujo principal bloqueado | Distribuir el build anterior y preparar hotfix |
| Dashboard | Error 5xx en `POST /dashboard` o CSV vacío con datos | Revertir el bundle y/o la Edge Function `dashboard` |
| Configuración | Build apuntando al entorno equivocado | No distribuir: corregir secretos y recompilar |

Regla de orden: **cliente primero, functions después, base de datos al final**.
La base de datos es el último recurso porque revertirla afecta a todos los
clientes.

## 2. Preparación (antes de cualquier cambio)

1. Registrar hora UTC, entorno, versión/commit, job de CI y síntoma.
2. Confirmar qué artefacto anterior es conocido como bueno (`last known good`):
   tag `v*`, SHA del bundle del dashboard y SHA de las functions.
3. Avisar a logística y conductores para evitar operaciones a medias.
4. Guardar evidencia (logs, capturas, filas afectadas) sin incluir secretos ni
   URLs firmadas.
5. Abrir un `hotfix/*` desde `main` si se va a corregir en código.

## 3. Android release

1. **Contener**: detener la distribución del build problemático y, si aplica,
   retirar el release en la tienda o marcarlo como no recomendado. No borrar el
   tag ni el release publicado.
2. **Revertir el cliente**: distribuir el APK/AAB anterior firmado con el mismo
   keystore. El pipeline de App Distribution usa `FIREBASE_TOKEN` y
   `FIREBASE_APP_ID_FULL`; el keystore se reconstruye desde `KEYSTORE_BASE64`,
   `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` (ver
   [docs/DESPLIEGUE.md](DESPLIEGUE.md)).
3. **Corregir**: crear `hotfix/<tema>` desde `main`, aplicar el fix con pruebas,
   compilar `fullRelease` con R8 y verificar que
   `BuildConfig.ENVIRONMENT == "production"` y que la URL base es la de
   producción (`PRODUCTION_SUPABASE_URL`).
4. **Verificar**: instalar en un dispositivo del piloto, hacer login con los
   cuatro roles, iniciar una ruta, confirmar una entrega y revisar Crashlytics.
5. Solo después de la verificación se fusiona el hotfix a `main` y `develop` y
   se crea un tag nuevo. El tag anterior se conserva como historial.

## 4. Supabase: Edge Functions

1. Identificar la última revisión conocida como buena de la function
   (`dashboard`, `health`, `routes`, `deliveries` o `notifications`).
2. Desde ese commit, desplegar de nuevo:

   ```bash
   supabase functions deploy dashboard --no-verify-jwt
   supabase functions deploy health --no-verify-jwt
   ```

3. Comprobar `GET /health` (200 en < 3 s) y una llamada autenticada a
   `POST /dashboard` con `action=session` para los roles `admin` y `logistics`.
4. Confirmar que `driver`/`store` siguen recibiendo 403 y que las URLs de
   evidencia siguen firmadas con TTL 3600.
5. Si el fallo viene de secretos, rotarlos con `supabase secrets set ...` y
   redesplegar las functions afectadas antes de dar por cerrado el incidente.

## 5. Supabase: migraciones y RPCs B5

**Nunca editar ni eliminar una migración ya aplicada.** Para revertir objetos de
B5 se crea una migración correctiva nueva, por ejemplo
`20261128160000_rollback_b5_dashboard_queries.sql`:

```sql
begin;

-- Ajustar las firmas a las definidas en 20261128150000_b5_dashboard_queries.sql.
revoke execute on function public.b5_dashboard_report_periods(text, timestamptz, timestamptz, text)
    from service_role;
drop function if exists
    public.b5_dashboard_report_periods(text, timestamptz, timestamptz, text);

commit;
```

Reglas:

- La migración correctiva se prueba en local (`supabase db reset` +
  `supabase test db`) y se aplica en producción con `supabase db push` tras
  aprobación manual.
- Si ya hay datos corruptos, **no** usar `drop` como única solución: detener la
  escritura, conservar una copia y coordinar una recuperación PITR. Después se
  reaplican las migraciones correctivas necesarias.
- Si solo falla una RPC, preferir un `create or replace` correctivo en una
  migración nueva antes que eliminar objetos.
- Verificar después: RLS activo en todas las tablas, `anon`/`authenticated` sin
  execute en RPCs B5, firma de URLs de evidencia con TTL 3600 y pendientes
  derivados de `route_stops`.

## 6. Dashboard web

1. Publicar de nuevo el artefacto `dashboard/dist/` del SHA conocido como bueno,
   o revertir el commit en `develop`/`main` y ejecutar:

   ```bash
   npm ci && npm run lint && npm run typecheck && npm run test -- --run && npm run build
   ```

2. Usar las variables `VITE_*` del entorno correcto (son públicas; sin
   `service_role`) e invalidar la caché del CDN.
3. Verificar login de `admin` y `logistics`, rechazo de `driver`/`store`, mapa,
   filtros, detalle de evidencia y exportación CSV.
4. Si el fallo está en la Edge Function y no en el bundle, revertir solo la
   function (sección 4) y mantener el dashboard actual.

## 7. Firebase App Distribution

1. En Firebase Console, marcar el build problemático como obsoleto y asignar el
   grupo de testers (`testers`, configurado en Firebase Console) al build
   anterior.
2. Avisar a los testers de que deben instalar la versión anterior; no borrar el
   historial de distribuciones, porque sirve como evidencia.
3. Verificar que al menos un dispositivo recibe la invitación, instala el build
   y completa un flujo de login + ruta + entrega.
4. Si el motivo fue una mala configuración de Firebase (app ID o token), rotar
   `FIREBASE_TOKEN` / `FIREBASE_APP_ID_FULL` y repetir la distribución.

## 8. Verificación final y cierre

- [ ] `GET /health` 200 y < 3 s; `POST` devuelve 405 con `Allow: GET, HEAD`.
- [ ] Login por rol correcto en Android y dashboard.
- [ ] `POST /dashboard` responde a las siete acciones B5.
- [ ] Evidencias visibles solo con URL firmada TTL 3600.
- [ ] Entrega y GPS sin duplicados por `client_id`.
- [ ] Sin crashes nuevos en Crashlytics y eventos Analytics presentes.
- [ ] RLS activo y auditoría de secretos sin cambios involuntarios.
- [ ] Resultado registrado en [docs/B5_PRUEBAS_Y_PILOTO.md](B5_PRUEBAS_Y_PILOTO.md).

Después de cerrar el incidente, documentar causa raíz, versión afectada y
medida preventiva en el issue o PR del hotfix.
