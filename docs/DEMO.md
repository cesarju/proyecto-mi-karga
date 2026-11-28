# Guion de demostracion (5 a 7 minutos)

Prototipo `demo`: todos los datos son falsos y estan en memoria. Cualquier
contrasena no vacia es valida. Usa siempre el APK `demoDebug`.

| Tiempo | Pantalla / accion | Mensaje clave |
| --- | --- | --- |
| 0:00 - 0:35 | Login con `tienda_sopocachi`, luego cerrar sesion y entrar como `logistica` | El rol cambia el menu y las acciones permitidas. |
| 0:35 - 1:30 | Como tienda: crear pedido con productos y cantidades. Como logistica: aprobarlo | El pedido nace `PENDIENTE` y pasa a `APROBADO` solo por logistica. |
| 1:30 - 2:20 | Como logistica: crear carga asignada a `jquispe` y vehiculo disponible | Se valida capacidad; la carga queda `ASSIGNED` y el vehiculo `EN_RUTA`. Llega una notificacion local de asignacion. |
| 2:20 - 3:10 | Como `jquispe`: abrir **Mi carga** y **Ruta** | El motor Vecino Mas Cercano ordena las paradas; el mapa muestra la polilinea o el fallback textual si no hay `MAPS_API_KEY`. |
| 3:10 - 3:50 | Simulador: aplicar desvio, trafico y sin conexion | El motor recalcula; un cambio critico dispara notificacion local y actualiza la ruta. |
| 3:50 - 5:00 | En la parada actual: ver productos, registrar entrega **PARCIAL** con cantidades entregadas y pendientes, adjuntar foto de ejemplo o intent de camara, dibujar firma con nombre del receptor y reportar incidencia grave | La UI no decide estados: el dominio valida la parcial, guarda evidencia/incidencia y dispara el recalculo. No se puede cerrar sin resultado. |
| 5:00 - 5:45 | Como `tienda_sopocachi`: lista de pedidos entregados y **Confirmar recepcion** | El boton solo existe en pedidos propios; el estado del pedido pasa a recibido. |
| 5:45 - 6:30 | Bandeja de notificaciones y **Historial** como `logistica`/`admin` | Tocar una notificacion abre carga, ruta o incidencia. El historial filtra por estado, conductor y fecha. |
| 6:30 - 7:00 | **Reportes** y luego mostrar CI/Release en GitHub | Graficos de barras y anillo dibujados en Compose: completadas, pendientes, parciales, fallidas, distancia/tiempo y rendimiento por conductor. El pipeline compila, prueba y sube el APK; el tag `v1.0.0-demo` publica la Release. |

## Preparacion rapida

1. Instalar el APK `app-demo-debug.apk` (artefacto del CI o build local).
2. Conceder permiso de notificaciones cuando Android 13+ lo pida.
3. Si el emulador no tiene camara, usar **Usar imagen de ejemplo** en la evidencia.
4. Si `MAPS_API_KEY` esta vacio, el mapa usa el fallback textual: no es un error.

## Cuentas

| Usuario | Rol |
| --- | --- |
| `admin` | `admin` |
| `logistica` | `logistics` |
| `jquispe` | `driver` |
| `tienda_sopocachi` | `store` |

## Notas para la defensa

- Enfatizar que las reglas de transicion y el recalculo viven en `domain`, no en Compose.
- Mostrar una incidencia grave (por ejemplo establecimiento cerrado) y explicar que
  llama al mismo `RutaUseCases` de la fase A2.
- Senalar que la interfaz `NotificationService` ya permite cambiar la implementacion
  local por FCM sin tocar casos de uso.
- Si algo falla en el emulador, usar los datos sembrados: ya hay rutas activas para
  `jquispe`, `jramirez` y `cmamani`.
