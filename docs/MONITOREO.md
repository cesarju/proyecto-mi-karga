# Monitorización - MiKarga (FASE B5)

Plan de observabilidad de la app Android, el dashboard, el backend y el pipeline.
Los umbrales iniciales son propuestas de configuración; se ajustan con los datos
del piloto. Ningún registro de monitorización debe contener tokens, contraseñas,
coordenadas exactas ni datos personales de tiendas o conductores.

## 1. Health check automático

- Workflow: `health.yml`, disparador `schedule` cada **10 minutos**
  (`*/10 * * * *`) y ejecución manual con `workflow_dispatch`.
- Objetivo: `GET https://<project>.supabase.co/functions/v1/health` con
  **timeout de 3 segundos** (SLO de respuesta).
- Esperado: `200` y cuerpo `{"status":"ok","time":"<ISO-8601 UTC>"}`.
- No requiere autenticación ni secretos. Un método distinto de `GET` devuelve
  `405` con `Allow: GET, HEAD` (comprobación del contrato, no fallo). `HEAD`
  responde 200 sin cuerpo.
- Regla de alerta propuesta: un fallo aislado genera aviso al canal técnico;
  **dos fallos consecutivos** abren incidente y se evalúa rollback de la última
  versión de functions desplegada.
- Un `200` confirma disponibilidad de la función; **no** valida RLS, sync ni
  reglas de negocio. Esas se cubren con las suites de [docs/api.md](api.md) y
  [docs/B5_PRUEBAS_Y_PILOTO.md](B5_PRUEBAS_Y_PILOTO.md).

## 2. Crashlytics

- Habilitado en el flavor `full`; el flavor `demo` no envía datos.
- Registrar fallos fatales y no fatales con claves de contexto: `flavor`,
  `BuildConfig.ENVIRONMENT`, `versionName`, `role`, `loadId` y `routeId`
  cuando estén disponibles.
- **No registrar**: UID completo, correos, tokens Firebase/FCM, claves de
  Supabase, URLs firmadas ni posiciones GPS exactas.
- Alertas propuestas:
  - nueva excepción fatal en `production`;
  - aumento brusco de crash-free users respecto a la versión anterior;
  - repetición de un mismo no-fatal en el flujo de sincronización o firma.
- Cada incidente se vincula al commit/release correspondiente y se cierra con
  la versión correctora.

## 3. Analytics: eventos operativos

Los nombres y parámetros instrumentados en `EventosAnalitica` son:

| Evento | Momento | Parámetros enviados |
| --- | --- | --- |
| `ruta_iniciada` | El conductor inicia el recorrido | `carga_id`, `conductor_id` |
| `ruta_finalizada` | Se cierran ruta y carga | `carga_id`, `ruta_id` |
| `parada_completada` | Entrega confirmada | `carga_id`, `ruta_id`, `parada_id` |
| `incidencia_registrada` | Se guarda una incidencia | `incidencia_id`, `carga_id`, `tipo`, `severidad` |
| `notificacion_abierta` | El usuario toca una push (deep link) | `notificacion_id`, `tipo`, `pantalla` |
| `recalculo_recibido` | Llega una nueva versión de ruta | `ruta_id`, `motivo`, `cumple_objetivo` |

Los valores son cadenas; `motivo`, `tipo`, `severidad` y `pantalla` son el
nombre del enum, no texto libre. El cumplimiento del objetivo de 5 s se mide
además con `route_updates.calc_ms` en base de datos.

Reglas comunes: parámetros pequeños y categóricos; sin descripción libre de la
incidencia en Analytics (esa queda en `incidents`, protegida por RLS); sin
lat/lng exactas. Objetivo de recálculo: p95 **<= 5 s** según
`route_updates.calc_ms`.

## 4. Paneles y alertas

| Señal | Fuente | Umbral inicial | Acción |
| --- | --- | --- | --- |
| Disponibilidad de `health` | `health.yml` | 2 fallos consecutivos o > 3 s | Abrir incidente, revisar functions |
| Recálculo lento | `route_updates.calc_ms` | p95 > 5000 ms en ventana móvil | Revisar matriz de distancias y fallback |
| Entregas no sincronizadas | cola local / reintentos WorkManager | crecimiento sostenido | Revisar red,storage y permisos del bucket |
| Fallos de FCM | `notification_outbox.status = 'failed'` | varios fallos seguidos | Revisar token OAuth y secreto del webhook |
| Errores de app | Crashlytics | nuevo fatal en producción | Bloquear siguiente distribución hasta corregir |
| Eventos de negocio | Analytics | caída de `ruta_iniciada`/`parada_completada` | Verificar login, roles y navegación |
| Reportes y CSV | `dashboard` RPCs | error 5xx o exportación vacía con datos | Revisar `b5_dashboard_*` y filtros de fecha |

Los paneles se organizan en tres vistas: **operativa** (health, flota activa,
entregas por estado, recálculos), **calidad** (crashes, eventos y sincronización)
y **seguridad** (auditoría, RLS y secretos).

## 5. Auditoría de seguridad

Realizar una revisión periódica (y siempre después de un despliegue de backend):

```sql
select relname, relrowsecurity
from pg_class
where relnamespace = 'public'::regnamespace and relkind = 'r'
order by relname;
```

Comprobaciones esperadas:

- `relrowsecurity = true` en **todas** las tablas de `public`.
- El rol `anon` no tiene políticas de lectura sobre datos operativos.
- `b5_assert_dashboard_access` y `b5_dashboard_*` no son ejecutables por
  `public`/`anon`/`authenticated`: solo por `service_role`, desde la Edge
  Function `dashboard`, con el UID y el rol validados.
- El bucket `evidences` sigue privado y las URLs firmadas expiran en 3600 s.
- `service_role` y `GOOGLE_MAPS_SERVER_KEY` solo existen en secretos de
  Supabase; no aparecen en el bundle web ni en el APK.
- `audit_log` registra las acciones administrativas y `users.active` solo lo
  cambia el rol `admin`.
- No se han editado migraciones ya aplicadas; cada cambio tiene una migración
  nueva (`snake_case`).

## 6. Rotación de secretos

| Secreto | Cadencia sugerida | Alcance de la rotación |
| --- | --- | --- |
| `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` | Solo si hay riesgo o cambio de firma | Actualizar GitHub Secrets y regenerar release; no invalidate instalaciones previas salvo cambio de app ID |
| `FIREBASE_TOKEN`, `FIREBASE_APP_ID_FULL` | 90 días o baja de un administrador | Actualizar GitHub Secrets y verificar App Distribution |
| `SUPABASE_ACCESS_TOKEN`, `SUPABASE_DB_PASSWORD`, `SUPABASE_PROJECT_REF` | 90 días o incidente | Actualizar GitHub Secrets y repetir `link`/`db push` en el siguiente despliegue |
| `PRODUCTION_SUPABASE_URL` | Al migrar de proyecto | Actualizar GitHub Secrets y la configuración de release |
| `FIREBASE_SERVICE_ACCOUNT`, `SUPABASE_WEBHOOK_SECRET`, `MIKARGA_INTERNAL_SECRET` | 90 días o incidente | `supabase secrets set ...` y redesplegar functions relacionadas |
| `GOOGLE_MAPS_SERVER_KEY` | 90 días o exposición accidental | Rotar en Google Cloud, actualizar el secreto y redesplegar `routes` |
| Claves `VITE_*` | Cuando rote el proyecto Firebase/Supabase | Regenerar el bundle del dashboard e invalidar caché |

Procedimiento: crear el valor nuevo, actualizar el secreto en el sistema
correspondiente, redesplegar lo que lo consume, verificar `health` y un flujo
real, y solo entonces revocar el valor anterior. Nunca publicar el valor en
issues, PRs ni logs; la rotación se registra solo con fecha y responsable.

## 7. Escalado y cierre

1. Detectar y clasificar: disponibilidad, datos, seguridad o cliente.
2. Abrir incidente con hora UTC, entorno, versión, señal y último cambio.
3. Aplicar mitigación (redeploy de functions, rollback de dashboard,
   distribución de build anterior); ver [docs/ROLLBACK.md](ROLLBACK.md).
4. Verificar health, RLS y un flujo de negocio antes de cerrar.
5. Registrar causa raíz y acciones correctoras en el PR o issue correspondiente.
