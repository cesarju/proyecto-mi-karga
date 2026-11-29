# Autenticacion y control de acceso por roles (Fase 2)

Documento de referencia de la autenticacion de MiKarga: Firebase Auth para las
credenciales, Supabase para el perfil/rol y Edge Functions para las operaciones
privilegiadas.

## 1. Arquitectura

```text
App Android
  ├── Firebase Auth REST (Identity Toolkit + Secure Token)
  │     login, refresh, recuperacion de contrasena
  └── Supabase (PostgREST + Edge Functions)
        Authorization: Bearer <Firebase ID token>
        apikey: <SUPABASE_ANON_KEY>
          ├── GET  /rest/v1/users?id=eq.<uid>   -> perfil + rol (RLS)
          ├── POST /functions/v1/resolve-username
          └── POST /functions/v1/admin-users    -> solo admin
```

Decisiones:

- **Sin SDK de Firebase en Android.** Se usa la API REST con `FIREBASE_API_KEY`,
  por lo que no hace falta `google-services.json`.
- **Sin SDK `firebase-admin` en Deno.** Las Edge Functions usan la Identity
  Toolkit Admin REST API con una cuenta de servicio (`jose` firma el JWT).
- **El gateway de Supabase no valida el JWT.** `verify_jwt = false` en
  `config.jsonc`; cada funcion valida el ID token de Firebase y consulta el rol
  en `public.users`.
- **RLS sigue siendo la ultima barrera.** Para que las consultas directas a
  Supabase funcionen, el proyecto debe tener habilitada la autenticacion de
  terceros con Firebase (seccion 5).

## 2. Roles y matriz de acceso

| Seccion | admin | logistics | driver | store |
| --- | :-: | :-: | :-: | :-: |
| Inicio | si | si | si | si |
| Usuarios | si | no | no | no |
| Tiendas | si | si | no | no |
| Productos | si | si | no | no |
| Vehiculos | si | si | no | no |
| Pedidos | si | si | no | no |
| Cargas | si | si | no | no |
| Rutas | si | si | no | no |
| Posiciones | si | si | no | no |
| Entregas | si | si | si | no |
| Incidencias | si | si | si | no |
| Mi carga | no | no | si | no |
| Mi ruta | no | no | si | no |
| Paradas | no | no | si | no |
| Mis pedidos | no | no | si | si |
| Mis entregas | no | no | no | si |

La matriz del cliente vive en `PermisosRol` (`domain/model/SeccionMenu.kt`). La
UI solo dibuja esas secciones y el grafo de navegacion bloquea la pantalla de
usuarios si el rol no es `admin`. El backend aplica la misma regla con RLS y con
la validacion de rol de `admin-users`.

## 3. Edge Functions

Ambas responden JSON. Formato de error uniforme:

```json
{ "error": { "code": "codigo_estable", "message": "Mensaje en espanol." } }
```

Codigos usados: `https_required`, `method_not_allowed`, `invalid_body`,
`validation_error`, `unauthorized`, `invalid_token`, `forbidden`,
`inactive_user`, `not_found`, `conflict`, `self_deactivation`,
`firebase_not_configured`, `firebase_error`, `database_error`, `internal_error`.

### 3.1 `POST /functions/v1/resolve-username`

Publica (la app la usa antes del login). Convierte un nombre de usuario en el
correo asociado sin filtrar que cuentas existen.

Solicitud:

```json
{ "username": "jquispe" }
```

Respuestas:

- `200 { "email": "juan.quispe@mikarga.bo" }`
- `404 { "error": { "code": "not_found", "message": "No se encontro una cuenta con ese usuario." } }`
  (mismo mensaje para usuario inexistente o inactivo)
- `422` si el usuario no cumple `^[a-zA-Z0-9._-]{3,32}$`
- `400` cuerpo invalido, metodo distinto de POST o HTTP fuera de localhost.

### 3.2 `POST /functions/v1/admin-users`

Requiere `Authorization: Bearer <Firebase ID token>` de un usuario **activo** con
rol `admin` en `public.users`.

| `action` | Campos | Respuesta |
| --- | --- | --- |
| `list` | — | `200 { "users": User[] }` |
| `create` | `name`, `username`, `email`, `password`, `role`, `storeId?` | `201 { "user": User }` |
| `update` | `userId`, `name`, `username`, `email`, `role`, `storeId?` | `200 { "user": User }` |
| `setActive` | `userId`, `active` | `200 { "user": User }` |
| `setAccessClaim` | `userId` | `200 { "user": User }` |

Reglas:

- `role` es uno de `admin`, `logistics`, `driver`, `store`.
- `storeId` es obligatorio **solo** para `store` y debe ser un UUID existente.
- `password` de 8 a 128 caracteres (solo en `create`).
- Un admin no puede desactivar su propia cuenta (`409 self_deactivation`).
- `create` crea primero la cuenta de Firebase y luego la fila en `users`; si la
  fila falla, se elimina la cuenta de Firebase (compensacion).
- `update` sincroniza `email`/`name` con Firebase y revierte si falla la fila.
- `setActive` deshabilita/habilita la cuenta de Firebase y actualiza
  `users.active`; si falla la fila, revierte Firebase.
- `create` asigna el custom claim `role: authenticated` exigido por Supabase
  Third-party Auth; sin el claim, el ID token se evalua como `anon` y RLS
  devuelve cero filas. `setAccessClaim` repara cuentas creadas antes de este
  ajuste (el usuario debe volver a iniciar sesion para obtener un token nuevo).
- Cada accion escribe en `audit_log`.

`User` = `{ id, name, username, email, role, store_id, active, created_at }`.
`id` es el UID de Firebase (texto), no un UUID.

## 4. Secretos y variables de entorno

Configurar en Supabase (`supabase secrets set ...`):

| Variable | Uso |
| --- | --- |
| `FIREBASE_PROJECT_ID` | Verificar `iss`/`aud` de los ID tokens y construir la URL de Identity Toolkit |
| `FIREBASE_SERVICE_ACCOUNT` | JSON completo de la cuenta de servicio (crear/editar/deshabilitar cuentas) |

`SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY` las inyecta Supabase
automaticamente; no se versionan.

```bash
supabase secrets set FIREBASE_PROJECT_ID=mi-proyecto
supabase secrets set FIREBASE_SERVICE_ACCOUNT="$(cat service-account.json)"
```

En `local.properties` de Android (nunca se versiona):

```properties
FIREBASE_API_KEY=...      # Web API key del proyecto
FIREBASE_PROJECT_ID=...   # mismo proyecto
FIREBASE_APP_ID=...       # opcional para Fase 2
FIREBASE_SENDER_ID=...    # opcional para Fase 2
SUPABASE_URL=https://<ref>.supabase.co
SUPABASE_ANON_KEY=...
```

El flavor `full` selecciona las claves por entorno: `fullDebug`/`fullStaging`
usan `SUPABASE_URL_STAGING`, `SUPABASE_ANON_KEY_STAGING` y
`FIREBASE_API_KEY_STAGING`; `fullRelease` usa las variantes `_PRODUCTION`. Si
alguna se deja vacia se usa el valor generico correspondiente. Las plantillas
estan en `local.properties.example` y ningun valor se versiona.

## 5. Firebase y Supabase: configuracion obligatoria

1. **Firebase console**
   - Authentication > Sign-in method: habilitar **Email/Password**.
   - Copiar la **Web API key** (Configuracion del proyecto > General).
   - Crear una cuenta de servicio (Configuracion del proyecto > Cuentas de
     servicio > Generar nueva clave privada) para `FIREBASE_SERVICE_ACCOUNT`.
2. **Supabase dashboard**
   - Authentication > Third-party auth (o Sign In / Providers): habilitar
     **Firebase** e indicar el `project_id`.
   - Esto permite que PostgREST valide el ID token de Firebase y exponga el
     claim `sub`, que es el que usan `current_uid()` y las politicas RLS.

Sin este paso, `GET /rest/v1/users` devuelve una lista vacia y el login termina
con "No se encontro tu perfil en MiKarga".

## 6. Flujo en la app

1. **Login** (`LoginScreen`): el identificador se valida; si no contiene `@` se
   resuelve con `resolve-username`; luego se autentica contra Firebase.
2. **Perfil**: con el ID token se lee `public.users`; si `active = false` se
   rechaza el acceso.
3. **Sesion**: `EncryptedSharedPreferences` (AES-256) guarda tokens y perfil.
   `SessionTokenProvider` refresca con `Mutex` (sin refrescos duplicados).
4. **401**: `AuthInterceptor` reintenta una vez con un token nuevo; si falla,
   limpia la sesion y la navegacion vuelve al login.
5. **Logout**: borra la sesion cifrada y `clearAllTables()` de Room.
6. **Navegacion**: `SessionViewModel` expone `Inicializando | SinSesion |
   ConSesion`; el grafo de autenticacion y el de la app se muestran segun el
   estado.

## 7. Pruebas automatizadas

```powershell
# Backend (desde backend/supabase/functions)
$env:DENO_DIR="E:\UnityTemp\opencode\deno-cache"
deno test
deno check resolve-username/index.ts admin-users/index.ts
deno fmt --check
deno lint

# Android
$env:JAVA_HOME="D:\Android Studio\jbr"
.\gradlew.bat ktlintCheck detekt assembleDebug testDebugUnitTest
```

Las pruebas Deno usan dependencias inyectadas (no tocan Firebase ni Supabase) y
cubren casos felices, sin token, token invalido, rol no autorizado, usuario
inactivo, validaciones y acciones de administracion. Las pruebas Android usan
MockK/Turbine para casos de uso, ViewModels e interceptor.

## 8. Prueba manual end-to-end

### 8.1 Identidades del seed

`seed.sql` crea los perfiles, pero **no crea cuentas de Firebase**. Los `id` del
seed (`uid_admin_001`, ...) son marcadores: para autenticar hay que vincular cada
perfil con un UID real de Firebase.

| Usuario | Correo | Rol |
| --- | --- | --- |
| `admin` | `admin@mikarga.bo` | admin |
| `logistica` | `logistica@mikarga.bo` | logistics |
| `jquispe` | `juan.quispe@mikarga.bo` | driver |
| `mchoque` | `maria.choque@mikarga.bo` | driver |
| `cmamani` | `carlos.mamani@mikarga.bo` | driver |
| `tienda_sopocachi` | `sopocachi@mikarga.bo` | store |
| `tienda_miraflores` | `miraflores@mikarga.bo` | store |
| `tienda_san_pedro` | `sanpedro@mikarga.bo` | store |

La contrasena es la definida al crear cada cuenta en Firebase Console
(Authentication > Users); Firebase no permite leerla, solo restablecerla.
Verifica que cada cuenta tenga el custom claim `role: authenticated`: sin el,
Supabase tratara el token como `anon` y no se veran datos.

### 8.2 Preparar el administrador

1. En Firebase console > Authentication > Users, crear `admin@mikarga.bo` con
   la contrasena que definas (minimo 8 caracteres).
2. Copiar el UID generado.
3. En Supabase SQL editor, vincular el perfil del seed (no tiene FKs entrantes):

   ```sql
   update public.users
      set id = '<UID_DE_FIREBASE>'
    where email = 'admin@mikarga.bo';
   ```

4. Desplegar las funciones y cargar los secretos (seccion 4).
5. Asignar el custom claim `role: authenticated` al UID (seccion 3.2,
   `setAccessClaim`) y volver a iniciar sesion en la app.

### 8.3 Crear el resto de usuarios

Desde **Usuarios > Nuevo usuario** crear `logistica`, conductores y tiendas. Esas
cuentas ya nacen con UID real de Firebase y quedan listas para iniciar sesion.
Para las tiendas, elegir la tienda del seed en el selector.

> Si se prefiere reutilizar los perfiles del seed de conductores/tiendas, hay que
> crear la cuenta en Firebase y actualizar `users.id`; al estar referenciados por
> cargas/pedidos, primero hay que actualizar las FKs. Para la prueba manual es
> mas simple crear cuentas nuevas desde la pantalla de administracion.

### 8.4 Checklist

- [ ] Login con correo y con nombre de usuario.
- [ ] Contrasena incorrecta muestra "Correo o contrasena incorrectos.".
- [ ] Usuario inexistente por username muestra el mensaje generico.
- [ ] "Olvidaste tu contrasena?" envia el correo de Firebase.
- [ ] Usuario inactivo/deshabilitado no puede entrar.
- [ ] Cerrar y reabrir la app conserva la sesion.
- [ ] Cerrar sesion vuelve al login y no quedan datos locales.
- [ ] Cada rol ve solo sus secciones en el menu.
- [ ] Un no-admin no puede abrir la pantalla de usuarios (guard de navegacion).
- [ ] Admin lista, crea, edita, activa y desactiva usuarios.
- [ ] El admin no puede desactivarse a si mismo (switch deshabilitado y 409 en backend).
- [ ] Crear con username/correo duplicado muestra el mensaje de conflicto.
- [ ] Crear rol `store` exige tienda.
- [ ] Un 401 (token revocado) devuelve al login.
