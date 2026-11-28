# Pruebas manuales FASE B4

Estos flujos aplican **solo al flavor `full`**. El flavor `demo` mantiene los
servicios B4 inertes (sin red, sin FCM y sin subida de evidencias).

## Prerrequisitos

1. Ejecutar las migraciones de `backend/supabase/migrations` y aplicar el seed de
   desarrollo. La migración B4 es `20261128140000_b4_delivery_sync.sql`.
2. Configurar `local.properties` (nunca versionarlo) con las claves reales:
   `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `FIREBASE_API_KEY`, `FIREBASE_PROJECT_ID`,
   `FIREBASE_APP_ID`, `FIREBASE_SENDER_ID` y `MAPS_API_KEY`. El proyecto compila con
   valores vacíos, pero FCM no funciona hasta completarlas.
3. Configurar en Supabase los secretos `FIREBASE_SERVICE_ACCOUNT`,
   `FIREBASE_PROJECT_ID`, `SUPABASE_WEBHOOK_SECRET`, `MIKARGA_INTERNAL_SECRET`,
   `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY` y `GOOGLE_MAPS_SERVER_KEY`.
4. Crear el webhook de base de datos sobre `INSERT` en
   `public.notification_outbox` apuntando a
   `/functions/v1/notifications` con la cabecera `x-mikarga-webhook-secret`.
5. Verificar que el UID de Firebase Auth de cada usuario coincida con
   `public.users.id`; de lo contrario RLS y las notificaciones no lo reconocen.
6. Instalar `app-full-debug.apk` en los dispositivos y conceder el permiso de
   notificaciones (Android 13+).

> Estado actual del repositorio: las claves locales están vacías y no existe
> `google-services.json`, así que estos flujos todavía deben ejecutarse en un
> entorno con credenciales reales. La app inicializa Firebase desde `BuildConfig`,
> por lo que el archivo `google-services.json` no es obligatorio.

## Flujo 1: entrega parcial sin conexión

Objetivo: comprobar que la confirmación se persiste primero en Room, se sube al
recuperar red y no se duplica al reintentar.

1. Iniciar sesión como `driver` con una carga asignada y una ruta con paradas
   pendientes. Abrir **Mi ruta / Recorrido** una vez con conexión para que la
   carga y las paradas queden en caché.
2. Activar modo avión.
3. Abrir la primera parada y pulsar **Registrar entrega**.
4. Marcar resultado **Parcial**: por ejemplo, entregar 8 de 12 unidades y dejar
   4 pendientes. Adjuntar una foto (se comprime a JPEG de hasta 1280 px) y
   escribir el nombre de quien recibe.
5. Opcionalmente registrar una incidencia de severidad `high`/`critical` con
   descripción; se guarda en la cola local junto con la posición.
6. Confirmar. La pantalla debe mostrar la entrega como **Pendiente de
   sincronizar**. Cerrar y reabrir la app sin conexión: el registro debe seguir
   visible con las cantidades y la evidencia local.
7. Desactivar el modo avión. Al recuperarse la red, `WorkManager` ejecuta
   `mikarga-sincronizar-entregas` (restricción `CONNECTED`, backoff exponencial de
   30 s y hasta 5 reintentos) en este orden:
   1. `PUT /storage/v1/object/evidences/<uid>/<clientId>/<uuid>.jpg`;
   2. `POST /functions/v1/deliveries/sync` con el mismo `clientId`;
   3. `POST /functions/v1/deliveries/incidents` si se registró una incidencia.
8. Verificar en Supabase:
   - `deliveries` tiene **una sola** fila para ese `clientId`;
   - `delivery_items` guarda 8 entregadas y 4 pendientes;
   - `storage.objects` contiene la evidencia en la carpeta privada del conductor;
   - `incidents` existe solo si se registró, con severidad `high`/`critical`;
   - una incidencia grave genera una fila en `route_updates` y notificaciones.
9. Repetir el paso 7 (o matar la app a mitad de la subida) y comprobar que el
   backend responde `duplicate: true` y no crea otra entrega.
10. Si esa era la última parada, verificar el cierre automático: la carga pasa a
    `completed`, el vehículo a `available`, la parada y la entrega quedan
    resueltas y el pedido pasa a `delivered`.
11. Iniciar sesión como la tienda del pedido, abrir **Mis entregas**, confirmar
    la recepción y abrir el historial: las evidencias deben mostrarse con URLs
    firmadas (TTL de 3600 s). La tienda no debe poder confirmar pedidos de otra
    tienda.

## Flujo 2: notificaciones entre dos dispositivos

Objetivo: comprobar el ciclo completo token → outbox → FCM HTTP v1 → deep link.

1. Instalar el flavor `full` en el dispositivo A (cuenta `driver`) y en el B
   (cuenta `logistics` o `admin`). Iniciar sesión en ambos y aceptar el permiso
   de notificaciones.
2. Al iniciar sesión, cada dispositivo obtiene su token FCM y lo envía a
   `POST /functions/v1/deliveries/device-token`. Verificar en
   `public.device_tokens` que hay una fila por UID. Al cerrar sesión la fila se
   borra; si FCM rota el token, `MiKargaMessagingService` lo vuelve a registrar.
3. Desde el dispositivo B (o el dashboard) asignar una carga al conductor del
   dispositivo A. El trigger `b4_loads_notify_assigned` inserta en
   `notification_outbox` con `screen = 'RUTA'` y `kind = 'load_assigned'`.
4. El webhook invoca `notifications`, que envía por FCM HTTP v1. Verificar:
   - dispositivo A muestra la notificación en el canal `mikarga_a3`;
   - al tocarla se abre `mikarga://notificacion/RUTA/<loadId>` y aparece
     **Recorrido**;
   - la fila del outbox pasa a `status = 'sent'` (o `failed` con `error`).
5. En el dispositivo A, reportar una incidencia grave durante una entrega.
   Verificar que el dispositivo B recibe `kind = 'critical_incident'` y que al
   tocarla abre **Incidencias**.
6. Probar el recálculo crítico: provocar un desvío mayor a 300 m en dos
   posiciones consecutivas, una incidencia de severidad alta o un corrimiento de
   ETA de 15 minutos o más (RN-15). Verificar:
   - el conductor recibe `screen = 'RUTA'`;
   - logística recibe `screen = 'SUPERVISION'`;
   - al tocar la de logística se abre **Supervisión**, que consulta
     `/deliveries/supervision` cada 15 s y muestra carga, próxima parada y ETA
     del recorrido activo.
7. Si una fila queda en `failed`, revisar el token OAuth de la cuenta de
   servicio, el scope `firebase.messaging` y el secreto del webhook. El outbox
   permite reintentar sin duplicar negocio.

## Comandos útiles

```bash
# Android (JDK 21)
.\gradlew.bat assembleFullDebug assembleDemoDebug
.\gradlew.bat testFullDebugUnitTest testDemoDebugUnitTest
.\gradlew.bat ktlintCheck detekt

# Backend
cd backend/supabase/functions
deno fmt --check && deno lint && deno test
```
