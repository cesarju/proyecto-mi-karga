# Manual de usuario - MiKarga (FASE B5)

Guía de uso por rol. La app Android tiene dos flavors: `demo` (datos falsos y
simulador, cualquier contraseña no vacía es válida) y `full` (Firebase Auth,
GPS, FCM y Storage reales). El dashboard web existe en B5 y solo acepta los
roles `admin` y `logistics` activos.

> Todas las imágenes son **marcadores**. Sustituir los archivos de
> `docs/capturas/` por capturas reales antes de la defensa o del piloto.

## Acceso

| Superficie | Quién puede entrar | Cómo entra |
| --- | --- | --- |
| Android `demo` | Los cuatro roles de demostración | Usuario `admin`, `logistica`, `jquispe` o `tienda_sopocachi`; contraseña no vacía |
| Android `full` | Usuarios de Firebase Auth con perfil activo en `users` | Mismo nombre de usuario; la app resuelve el correo y valida el ID token |
| Dashboard web | Solo `admin` y `logistics` activos | Firebase Auth en la página; token enviado a `POST /dashboard` |

Un `driver` o una `store` que intente entrar al dashboard recibe **403**. Un
perfil inactivo tampoco puede operar. Las credenciales reales se gestionan en
Firebase Console; nunca se comparten por issue, correo o chat.

> [Captura pendiente: login por rol](capturas/01-login-por-rol.png)

## 1. Administrador (`admin`)

**En el dashboard web**

1. Iniciar sesión con la cuenta `admin` y comprobar que el menú muestra Flota,
   Entregas y Reportes.
2. **Flota**: abrir el mapa Leaflet; cada marcador corresponde a un vehículo con
   carga. La leyenda muestra patente, conductor, estado de la carga y última
   posición conocida (no es continua si el recorrido está detenido).
3. **Entregas**: filtrar por estado (`pending`, `completed`, `partial`,
   `failed`), tienda, conductor y rango de fechas. Abrir una fila para ver el detalle:
   ítemes entregados/pendientes, incidencias y foto/firma de evidencia.
4. **Reportes**: revisar el resumen (totales por estado, kilómetros, duración y
   puntualidad), cambiar la granularidad día/semana/mes en las gráficas y pulsar
   **Exportar CSV**. El CSV usa los mismos filtros que la pantalla.
5. Cerrar sesión al terminar; las URLs de evidencia expiran en 3600 s, por lo
   que una pestaña abierta muchas horas debe recargarse.

**En Android**

6. Gestionar usuarios (alta, edición, activación/desactivación) desde
   **Usuarios**: los cambios se auditan y un admin no puede desactivarse a sí
   mismo.
7. Consultar **Historial**, **Reportes** y **Supervisión** con el mismo
   significado que en el dashboard.

> [Captura pendiente: dashboard admin/flota](capturas/08-dashboard-flota.png)
>
> [Captura pendiente: dashboard reportes y CSV](capturas/10-dashboard-reportes-csv.png)

## 2. Logística (`logistics`)

**En Android**

1. Entrar con `logistica` y abrir **Pedidos**. Revisar los pedidos en estado
   `requested` y aprobarlos (`approved`).
2. Crear una **Carga**: seleccionar pedidos, conductor y vehículo. El sistema
   valida que la suma de `cantidad × peso` no supere `capacity_kg` y que ni el
   vehículo ni el conductor tengan otra carga activa (`assigned`/`in_transit`).
3. Definir la **Ruta**: el orden de visita se calcula con vecino más cercano
   desde la planta y se deduplica un establecimiento por parada. Revisar ETA y
   `total_km` antes de asignar.
4. Iniciar/supervisar el recorrido. **Supervisión** actualiza cada 15 s la
   carga, la próxima parada y el ETA de los conductores activos; mantiene el
   último estado en caché si no hay red.
5. Ante un desvío > 300 m en dos posiciones consecutivas, una incidencia alta o
   un cambio en la carga, recibir la notificación de recálculo. Solo se
   reordenan las paradas pendientes y aumenta la versión de la ruta.

**En el dashboard web**

6. Acceder con `logistics` a **Flota**, **Entregas** y **Reportes** con los
   mismos filtros del admin, sin poder gestionar usuarios.
7. En **Entregas**, usar el detalle para revisar evidencia e incidencias de una
   entrega parcial antes de cerrar el día; exportar el CSV del periodo.
8. Verificar que una parada todavía sin entrega aparece como **pendiente**:
   no es una entrega fallida ni una fila nueva en la base de datos.

> [Captura pendiente: pedido y carga](capturas/02-pedido-y-carga.png)
>
> [Captura pendiente: ruta optimizada y simulador](capturas/03-ruta-optimizada-y-simulador.png)
>
> [Captura pendiente: dashboard entregas/detalle](capturas/09-dashboard-entregas.png)

## 3. Conductor (`driver`)

1. Iniciar sesión con `jquispe` (demo) o su usuario `full`. Solo ve **su**
   carga activa; no puede ver la de otros conductores.
2. Abrir **Mi ruta / Recorrido** (con red la primera vez, para que quede en
   caché) y pulsar **Iniciar ruta**. El GPS se comparte cada 30 segundos
   (configurable) mientras el recorrido esté activo.
3. Llegar a la parada y pulsar **Registrar entrega**:
   - **Completa**: todas las unidades entregadas.
   - **Parcial**: indicar unidades entregadas y pendientes por producto; el
     pedido queda en estado `partial` y la tienda debe confirmar recepción.
   - **Falla**: solo si no se pudo entregar; se registra con su motivo.
4. Adjuntar foto de evidencia (JPEG comprimido, hasta 1280 px) y firma, y
   escribir el nombre de quien recibe. En `full` los archivos se suben al bucket
   privado `evidences` antes de enviar la entrega.
5. Registrar una **Incidencia** con tipo, severidad (`low`, `medium`, `high`,
   `critical`) y descripción. Una incidencia alta/crítica dispara el recálculo
   de las paradas pendientes.
6. Si no hay cobertura: guardar igualmente. La pantalla muestra **Pendiente de
   sincronizar**; al recuperar red, WorkManager reenvía evidencia, entrega e
   incidencia con el mismo `client_id`, sin duplicarlos.
7. Si recibe **Recalculo recibido**, abrir la ruta para ver el nuevo orden;
   las paradas ya completadas no se reordenan.
8. Al cerrar la última parada, la carga pasa a `completed`, el vehículo queda
   `available` y se registra `ruta_finalizada`.

> [Captura pendiente: entrega parcial, evidencia e incidencia](capturas/04-entrega-parcial-evidencia-incidencia.png)
>
> [Captura pendiente: notificaciones y recepción](capturas/05-notificaciones-y-recepcion.png)

## 4. Tienda (`store`)

1. Entrar con `tienda_sopocachi` (demo) o su usuario `full`. Solo ve sus
   pedidos y sus entregas.
2. Crear un **Pedido**: elegir productos y cantidades; queda en `requested`
   hasta que logística lo apruebe.
3. Cuando llegue el reparto, abrir **Mis entregas** y pulsar **Confirmar
   recepción**, indicando quién recibió. Solo puede confirmar **sus propios**
   pedidos; no puede aprobar cargas ni cambiar destinos.
4. En el **Historial** puede ver el detalle y las evidencias con URLs firmadas
   (válidas 3600 s). Si la entrega fue parcial, queda registrado lo pendiente
   para el siguiente reparto.
5. Recibir las notificaciones de asignación y entrega en el dispositivo; al
   tocarlas se abre la pantalla correspondiente.

> [Captura pendiente: confirmación de recepción](capturas/05-notificaciones-y-recepcion.png)

## Reglas que aplican a todos los roles

- Ninguna pantalla permite introducir secretos, tokens ni claves de API.
- El dashboard no está disponible para `driver` ni `store`.
- Si una acción falla por permisos, no reintentar cambiando de cuenta: revisar
  el rol activo con el administrador.
- Reportar incidencias de la app con entorno (`BuildConfig.ENVIRONMENT`),
  versión, rol, pasos para reproducir y captura, sin incluir credenciales.

## Galería de marcadores

| Archivo | Contenido previsto |
| --- | --- |
| `capturas/01-login-por-rol.png` | Login de los cuatro roles |
| `capturas/02-pedido-y-carga.png` | Pedido aprobado y carga asignada |
| `capturas/03-ruta-optimizada-y-simulador.png` | Orden de paradas y ETA |
| `capturas/04-entrega-parcial-evidencia-incidencia.png` | Entrega parcial con foto/firma e incidencia |
| `capturas/05-notificaciones-y-recepcion.png` | Push y confirmación de tienda |
| `capturas/06-reportes.png` | Reportes Android |
| `capturas/07-ci-y-release.png` | Pipelines y release |
| `capturas/08-dashboard-flota.png` | Mapa Leaflet de flota |
| `capturas/09-dashboard-entregas.png` | Filtros y detalle de entregas |
| `capturas/10-dashboard-reportes-csv.png` | Gráficas y exportación CSV |
