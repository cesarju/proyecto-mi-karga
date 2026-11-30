# Que es real y que se simula en el prototipo `demo`

Este documento es explicito para la defensa: el prototipo demuestra logica de
negocio y UI reales en el dispositivo, pero **no** habla con un backend ni con
servicios de produccion. El flavor `demo` inyecta repositorios falsos mediante Hilt.

## Real (implementado y probado)

| Capacidad | Donde vive | Evidencia |
| --- | --- | --- |
| Reglas de pedidos, cargas, capacidad y estados | `domain/model`, `domain/reglas`, `domain/usecase` | Pruebas unitarias en `src/testDemo` |
| Motor de rutas Vecino Mas Cercano, distancias y deteccion de cambios | `domain/reglas`, `domain/service/RoutingService` | Pruebas del motor y del recalculo de A2 |
| Validacion de entrega parcial (cantidades entregadas + pendientes obligatorias) | `domain/reglas`/`domain/usecase` | Pruebas unitarias de validacion |
| Actualizacion automatica de parada, entrega, pedido, carga y vehiculo | `domain` | Pruebas de transiciones de estado |
| Generacion de reportes (conteos, distancia/tiempo, rendimiento) | `domain` | Pruebas unitarias de reportes |
| Interfaz `NotificationService` y bandeja in-app | `domain/service` + UI | Implementacion local injectionada en `demo` |
| UI Compose, navegacion por rol, tema claro/oscuro, splash e icono vectorial | `ui/` | Build `demoDebug` |
| Notificaciones locales de Android con permiso Android 13+ | `app/src/main` + implementacion local | Manifest y codigo de permisos |
| CI y release por tag | `.github/workflows/` | Artefacto `mikarga-demo-debug` y GitHub Release `v*` |

## Simulado (Fake en flavor `demo`)

| Elemento | Como se simula | Como se completa en modo full |
| --- | --- | --- |
| Autenticacion | Login por nombre de usuario; cualquier contrasena no vacia; sesion en memoria | Firebase Auth con correo, tokens y sesion persistente |
| Roles y permisos | `SeccionMenu`/`PermisosRol` locales segun usuario sembrado | RLS de Supabase + claims/Edge Functions verificados en servidor |
| Backend y persistencia | Repositorios `Fake*` en memoria; se reinician al matar la app | Supabase PostgreSQL, Room como cache y sincronizacion con WorkManager |
| Pedidos y cargas sembrados | `DemoDatos`/`FakeCargaRepository` | Consultas HTTP a Edge Functions con RLS por rol |
| GPS continuo | Posicion del conductor interpolada por el simulador | Fused Location Provider con permisos y foreground service |
| Trafico y sin conexion | Botones del simulador que inyectan eventos | API de trafico real y ConnectivityManager + reintentos |
| Mapa y ruta en calles | Polilinea directa sobre el mapa; si `MAPS_API_KEY` esta vacio, fallback textual | Google Routes API v2 desde el backend (`routes/geometry`), con respaldo OSRM/OpenStreetMap; la app guarda la polilinea en Room y usa linea recta solo como ultimo respaldo |
| Camara y evidencia | Intent de camara + selector de imagen + imagen de ejemplo incluida | Subida a Supabase Storage con compresion y metadatos |
| Firma | Lienzo Compose rasterizado en memoria | Firma como archivo firma almacenado en Storage |
| Notificaciones push | Notificaciones locales del sistema + bandeja in-app | Implementacion FCM de `NotificationService` con tokens por usuario |
| Incidencias y recalculo | Incidencia grave llama al motor local | Edge Function recalcula y persiste la ruta; FCM avisa a logistica |
| Distancia y tiempo | Calculados por la geometria local del motor | Datos de distancia/duracion reales del proveedor de mapas |
| Reportes | Agregados en memoria sobre el estado actual | Consultas SQL/materialized views en el dashboard/backend |
| Crashlytics/App Distribution | No conectados | Firebase Crashlytics y distribucion por release interno |

## Como migrar al modo full

1. Anadir un flavor `full` con `BuildConfig.ENVIRONMENT = "production"` y claves reales.
2. Reemplazar los bindings de `DemoRepositoryModule` por repositorios Retrofit/Room.
3. Sustituir el login falso por Firebase Auth y validar roles en el servidor (RLS).
4. Implementar `NotificationService` con FCM; los casos de uso no cambian.
5. Usar Fused Location Provider y Directions API en `RoutingService`.
6. Subir evidencia y firmas a Storage; sincronizar con WorkManager.
7. Habilitar Crashlytics, App Distribution y el dashboard web.

## No estado en el prototipo

- No hay dinero, facturacion ni firmas legales reales.
- No hay datos personales reales; las rutas y tiendas son ficticias.
- El APK de release no esta firmado: el workflow adjunta el APK `demoDebug` a la Release.
