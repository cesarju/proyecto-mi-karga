# Despliegue - MiKarga (FASE B5)

Guía operativa para publicar Android, dashboard y backend en **staging** y
**producción**. Todo el tráfico es HTTPS. Los secretos viven en GitHub Actions
o en Supabase; **nunca** en el repositorio, `local.properties` ni logs.

## 1. Entornos y ramas

| Entorno | Origen | Backend / Firebase | Android | Dashboard |
| --- | --- | --- | --- | --- |
| Desarrollo local | `feature/*` | Supabase local o staging | `demoDebug`, `fullDebug` | `npm run dev` |
| Staging | `develop` | Proyecto Supabase y app Firebase de staging | `fullDebug`/`fullStaging` distribuidos por App Distribution | build de Vite con variables de staging |
| Producción | `main` (tras aprobación manual) y tag `v*` | Proyecto Supabase y app Firebase de producción | `fullRelease` con R8 y firma de release | build de Vite con variables de producción |

Reglas de Git Flow:

- Los cambios entran a `develop` y `main` por Pull Request con CI en verde.
- `cd-backend.yml` se ejecuta al llegar a `main` y **requiere aprobación manual**
  del entorno `production` antes de tocar la base de datos o las functions.
- La rama `release/*` y el tag `v*` solo se crean si **todas** las verificaciones
  (Android, dashboard, backend y piloto) están en verde. No se hace push directo
  a `main` ni se borran tags publicados.

## 2. Secretos necesarios

### GitHub Actions (nombres exactos, sin valores)

| Secreto | Uso |
| --- | --- |
| `KEYSTORE_BASE64` | Keystore de release codificado en base64 para el build firmado |
| `KEYSTORE_PASSWORD` | Contraseña del keystore |
| `KEY_ALIAS` | Alias de la clave de firma |
| `KEY_PASSWORD` | Contraseña de la clave dentro del keystore |
| `FIREBASE_TOKEN` | Token CI para Firebase App Distribution |
| `FIREBASE_APP_ID_FULL` | App ID de Firebase del flavor `full` |
| `SUPABASE_ACCESS_TOKEN` | CLI de Supabase para `link`, `db push` y `functions deploy` |
| `SUPABASE_PROJECT_REF` | Referencia del proyecto Supabase de producción |
| `SUPABASE_DB_PASSWORD` | Contraseña de base de datos para `supabase link` |
| `PRODUCTION_SUPABASE_URL` | URL de producción para verificación y configuración del release |

Si falta alguno, el job correspondiente debe fallar con un mensaje claro: no se
sustituyen por valores de ejemplo ni por claves de desarrollo.

### Supabase Secrets (configurados con `supabase secrets set`)

`FIREBASE_SERVICE_ACCOUNT`, `FIREBASE_PROJECT_ID`, `MIKARGA_WEBHOOK_SECRET`,
`MIKARGA_INTERNAL_SECRET`, `GOOGLE_MAPS_SERVER_KEY`, `SUPABASE_URL` y
`SUPABASE_SERVICE_ROLE_KEY`. La clave de Google Maps de servidor solo se lee en
la Edge Function `routes`; nunca se envía a Android ni al dashboard.

### Variables del dashboard (`VITE_*`)

`VITE_SUPABASE_URL`, `VITE_SUPABASE_ANON_KEY`, `VITE_FIREBASE_API_KEY`,
`VITE_FIREBASE_AUTH_DOMAIN`, `VITE_FIREBASE_PROJECT_ID` y `VITE_FIREBASE_APP_ID`.
Son **públicas** y quedan en el bundle: no colocar ahí la `service_role` ni
ninguna clave de servidor.

## 3. Android

### Verificación continua (`ci.yml`)

El job `android` ejecuta, en cada push/PR a `develop`/`main`:

```bash
./gradlew ktlintCheck detekt
./gradlew assembleFullDebug assembleDemoDebug
./gradlew testFullDebugUnitTest testDemoDebugUnitTest
```

El job `instrumented` ejecuta `connectedDemoDebugAndroidTest` en un emulador
API 34. La verificación local completa incluye además:

```powershell
.\gradlew.bat ktlintCheck detekt assembleFullDebug testFullDebugUnitTest
.\gradlew.bat connectedDemoDebugAndroidTest
.\gradlew.bat connectedFullDebugAndroidTest
.\gradlew.bat jacocoDebugUnitTestReport jacocoFullDebugUnitTestReport
.\gradlew.bat jacocoTestCoverageVerification jacocoFullDebugUnitTestCoverageVerification
```

`connectedFullDebugAndroidTest` necesita un dispositivo o emulador y cubre los
flujos Compose/Espresso críticos. La cobertura mínima es **80 % en `domain` y
`data`**.

### Restaurar el keystore en el runner

El keystore no se versiona. En el job de release se reconstruye desde el secreto:

```bash
mkdir -p signing
printf '%s' "$KEYSTORE_BASE64" | base64 --decode > signing/mikarga-release.jks
chmod 600 signing/mikarga-release.jks
```

En Windows, de forma local y con la variable ya inyectada en el entorno:

```powershell
[IO.File]::WriteAllBytes("mikarga-release.jks", [Convert]::FromBase64String($env:KEYSTORE_BASE64))
```

Después se usan `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` en la
configuración de firma. Al terminar el job se elimina el archivo temporal. El
build `fullRelease` compila con R8 activo; verificar que
`BuildConfig.ENVIRONMENT == "production"` y que apunte a
`PRODUCTION_SUPABASE_URL`.

### Firebase App Distribution

- En `develop`, el job `distribute` de `ci.yml` compila `assembleFullRelease`
  (firmado y con R8) y lo publica en el grupo `testers` de Firebase App
  Distribution. El grupo y los correos se gestionan en Firebase Console, no en
  el repositorio.
- El job usa `FIREBASE_TOKEN`, `FIREBASE_APP_ID_FULL` y los secretos del
  keystore; el fixture firmado y `mapping.txt` se suben como artefactos.
- Cada distribución debe incluir notas con el commit, el flavor y el entorno.
- Confirmar en la consola de App Distribution que el build aparece como
  `sent`/`accepted` y que un dispositivo del piloto puede instalarlo.

## 4. Backend Supabase

### Staging

Aplicar migraciones y functions desde `develop` con la CLI (o el job `backend`
de `ci.yml` para verificaciones):

```bash
cd backend
supabase link --project-ref "<REF_DE_STAGING>"
supabase db reset          # solo en local; en staging usar supabase db push
supabase db push
supabase functions deploy dashboard
supabase functions deploy health
```

`config.jsonc` ya fija `verify_jwt: false` para todas las functions, porque
cada una valida el token por código (o es pública, como `health`).
La function `dashboard` acepta orígenes CORS mediante la variable
`DASHBOARD_ALLOWED_ORIGINS` (lista separada por comas). Si no se configura, usa
solo `http://localhost:5173` y `http://127.0.0.1:5173`; en producción debe
incluir el origen exacto del dashboard. `20261128150000_b5_dashboard_queries.sql` debe aplicarse **después** de las
migraciones B1-B4. Nunca editar una migración ya aplicada: crear una nueva
migración correctiva si hace falta.

### Producción (`cd-backend.yml`)

1. El workflow se dispara al fusionar en `main`.
2. Las verificaciones de SQL y Deno (`deno fmt --check`, `deno lint`,
   `deno test`, `deno check` y pruebas SQL) ya las ejecutó `ci.yml` antes del
   merge a `main`.
3. El entorno `production` queda **en espera de aprobación manual**.
4. Tras la aprobación: `supabase link --project-ref "$SUPABASE_PROJECT_REF"`
   (usa `SUPABASE_DB_PASSWORD`), `supabase db push` y
   `supabase functions deploy --project-ref "$SUPABASE_PROJECT_REF"`, que
   publica todas las Edge Functions del proyecto.
5. Verificar `GET /health` antes de dar por terminado el despliegue.

Si `db push` falla, se detiene el despliegue de functions: no se publica código
que espere una RPC inexistente.

## 5. Dashboard

```bash
cd dashboard
npm ci
npm run lint
npm run typecheck
npm run test -- --run
npm run build
```

El resultado de `npm run build` (`dashboard/dist/`) se publica en el hosting
configurado para el entorno. Usar las variables `VITE_*` del entorno correcto y
confirmar que el bundle no contiene secretos. Después de publicar, invalidar la
caché del CDN y comprobar que:

- el login solo admite `admin`/`logistics` activos;
- el mapa Leaflet carga la flota sin errores;
- el filtro de entregas y el detalle muestran evidencia con URLs firmadas;
- los reportes grafican datos y exportan CSV.

## 6. Health endpoint

```bash
curl -sS -i -m 3 https://<project>.supabase.co/functions/v1/health
```

Esperado: `200` con `{"status":"ok","time":"<ISO-8601 UTC>"}` y
`Cache-Control: no-store`. Una llamada con método distinto de `GET` debe dar
`405` y `Allow: GET, HEAD`. `health.yml` repite la comprobación cada 10 minutos con
timeout de 3 segundos; el plan de alertas está en
[docs/MONITOREO.md](MONITOREO.md).

## 7. Verificación posterior al despliegue

- [ ] `GET /health` responde 200 en menos de 3 s.
- [ ] Login Android por los cuatro roles; el dashboard rechaza `driver`/`store`.
- [ ] `POST /dashboard` responde a las siete acciones con datos del entorno.
- [ ] Mapa de flota, filtros de entregas, detalle con evidencia (TTL 3600) y
      reportes con CSV funcionan.
- [ ] Sync offline de entregas y GPS: sin duplicados por `client_id`.
- [ ] Notificación FCM y registro de eventos en Analytics/Crashlytics.
- [ ] RLS habilitado en todas las tablas y bucket `evidences` privado.
- [ ] Resultados registrados en
      [docs/B5_PRUEBAS_Y_PILOTO.md](B5_PRUEBAS_Y_PILOTO.md) (sin asumir que
      están aprobados).

Ante cualquier fallo crítico, seguir [docs/ROLLBACK.md](ROLLBACK.md).
