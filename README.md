# MiKarga

Aplicacion Android de gestion logistica, geolocalizacion y rutas dinamicas para la
distribucion de productos lacteos. Caso de estudio: **PIL Andina S.A.**, La Paz y El Alto,
Bolivia.

> **Estado: FASE B5.** B4 (entregas, incidencias, evidencias y notificaciones) esta
> completo. B5 incorpora el dashboard web React/TS, las Edge Functions `dashboard` y
> `health`, las RPCs de consulta, Crashlytics/Analytics, pruebas Compose/Espresso, R8 en
> release y el pipeline CI/CD completo. El piloto y la verificacion final estan
> documentados en [docs/B5_PRUEBAS_Y_PILOTO.md](docs/B5_PRUEBAS_Y_PILOTO.md) con
> resultados **pendientes de ejecucion**.

## Stack

| Capa | Tecnologia |
| --- | --- |
| App Android | Kotlin, Jetpack Compose, Material 3, MVVM, Hilt, Retrofit/OkHttp, kotlinx.serialization, Room, WorkManager, Navigation Compose, Coroutines/Flow, Timber |
| Backend | Supabase (PostgreSQL con RLS, Edge Functions en TypeScript/Deno, Storage) |
| Servicios Google/Firebase | Google Maps SDK, Fused Location Provider, Firebase Auth, Cloud Messaging, App Distribution, Crashlytics y Analytics (flavor `full`) |
| Dashboard | React + TypeScript + Vite + Supabase JS + Leaflet, con Firebase Auth para `admin`/`logistics` |
| Calidad | ktlint, detekt, JaCoCo (>= 80 % en `domain` y `data`), Vitest, Deno test, k6, GitHub Actions |

## Roles y accesos

| Usuario | Rol | Que puede hacer |
| --- | --- | --- |
| `admin` | `admin` | Todo: usuarios, cargas, supervision, entregas, historial, reportes y dashboard |
| `logistica` | `logistics` | Pedidos, cargas, rutas, incidencias, historial, reportes y dashboard |
| `jquispe` | `driver` | Ver su carga, recorrido, simulator y registrar entregas |
| `tienda_sopocachi` | `store` | Crear pedidos y confirmar recepcion de los suyos |

El flavor `demo` usa autenticacion y datos falsos en memoria; cualquier
contrasena no vacia es valida. El flavor `full` valida el ID token de Firebase y
el rol activo en `public.users`. El dashboard web solo admite `admin` y
`logistics`; `driver` y `store` reciben 403.

Otros conductores sembrados para senales/supervision: `jramirez`
(`uid_driver_002`) y `cmamani` (`uid_driver_003`).

## Estructura del monorepo

```text
.
├── app/
│   ├── src/main/java/bo/umsa/mikarga/
│   │   ├── domain/         # modelos, reglas, repositorios, servicios y casos de uso
│   │   ├── ui/             # Compose, navegacion, ViewModels y tema
│   │   └── di/             # modulo Hilt de produccion
│   ├── src/demo/java/      # repositorios falsos, motor de rutas y simulador
│   ├── src/full/java/      # integraciones reales (Auth, GPS, FCM, Storage)
│   ├── src/test*/          # pruebas unitarias por variante
│   └── src/androidTest*/   # pruebas Compose/Espresso
├── backend/supabase/       # migraciones SQL, Edge Functions y pruebas del backend
├── dashboard/              # app React + TS + Vite (Fase B5)
├── docs/                   # documentacion tecnica, manuales y guion de demo
├── load-tests/             # pruebas de carga
├── .github/workflows/      # ci.yml, cd-backend.yml, health.yml, release.yml
├── AGENTS.md               # contexto permanente del proyecto
└── CONTRIBUTING.md         # flujo de trabajo y convenciones
```

## Requisitos

- JDK 17 (usado por CI; Java 25 rompe la configuracion de AGP)
- Android SDK con **API 36** y Build Tools 36
- Android Studio (Ladybug o superior recomendado)
- Node.js 20+ y npm para el dashboard
- Deno 2 y Supabase CLI para backend
- Gradle mediante el wrapper incluido (`./gradlew` / `.\gradlew.bat`)

Si tu equipo tiene varios JDK, en PowerShell fija Java 17 antes de Gradle:

```powershell
$env:JAVA_HOME = "C:\Users\$env:USERNAME\.jdks\jbr-17.0.14"
```

## Configuracion local

1. Copia `local.properties.example` a `local.properties`.
2. Completa `sdk.dir` con la ruta de tu SDK.
3. Para el flavor `demo` no hacen falta secretos: `MAPS_API_KEY` puede quedar
   vacio y el mapa usa un fallback textual.
4. Para el flavor `full`, completa `SUPABASE_URL`, `SUPABASE_ANON_KEY` y las
   claves de Firebase. Las variantes pueden usar sufijos `_STAGING` y
   `_PRODUCTION`. Se inyectan en `BuildConfig` y en el manifiesto; **nunca** se
   versionan.

```properties
sdk.dir=C:/Users/TU_USUARIO/AppData/Local/Android/Sdk
SUPABASE_URL=
SUPABASE_ANON_KEY=
SUPABASE_URL_STAGING=
SUPABASE_ANON_KEY_STAGING=
SUPABASE_URL_PRODUCTION=
SUPABASE_ANON_KEY_PRODUCTION=
MAPS_API_KEY=
FIREBASE_API_KEY=
FIREBASE_PROJECT_ID=
FIREBASE_APP_ID=
FIREBASE_SENDER_ID=
FIREBASE_API_KEY_STAGING=
FIREBASE_API_KEY_PRODUCTION=
```

Para el dashboard, copia `dashboard/.env.example` a `dashboard/.env.local` y
completa solo las variables `VITE_*` publicas. Nunca poner la `service_role` de
Supabase en el bundle.

## Inicio rapido

### Android

```powershell
.\gradlew.bat ktlintCheck detekt assembleDemoDebug testDemoDebugUnitTest
.\gradlew.bat assembleFullDebug testFullDebugUnitTest
.\gradlew.bat connectedDemoDebugAndroidTest          # requiere dispositivo/emulador (CI)
.\gradlew.bat connectedFullDebugAndroidTest          # requiere dispositivo/emulador
.\gradlew.bat jacocoDebugUnitTestReport jacocoFullDebugUnitTestReport
.\gradlew.bat jacocoTestCoverageVerification jacocoFullDebugUnitTestCoverageVerification
```

No existen las tareas `assembleDebug` ni `testDebugUnitTest`: el proyecto usa
los flavors `demo` y `full` (por ejemplo `testDemoDebugUnitTest`).

### Dashboard

```bash
cd dashboard
npm ci
npm run typecheck
npm run lint
npm run format:check
npm run test -- --run
npm run build
```

### Backend

```bash
cd backend
supabase start
supabase db reset      # aplica migraciones + seed.sql (incluye B5)
supabase test db
cd supabase/functions
deno fmt --check && deno lint && deno test
deno check dashboard/index.ts health/index.ts
```

Sin Docker se puede usar `./supabase/dev/run_local_checks.ps1` desde
`backend/supabase`.

## CI/CD

| Workflow | Cuando | Que hace |
| --- | --- | --- |
| `.github/workflows/ci.yml` | Push a `develop`/`main`, PRs a `develop`/`main` y ejecución manual | Jobs `android`, `backend`, `dashboard` e `instrumented`; en `develop` compila `fullRelease` firmado con R8 y lo distribuye a Firebase App Distribution |
| `.github/workflows/cd-backend.yml` | Push a `main` | `db push` y deploy de functions en produccion con **aprobacion manual** |
| `.github/workflows/health.yml` | Cron cada 10 minutos | `GET /health` con timeout de 3 s (SLO) |
| `.github/workflows/release.yml` | Tag `v*` | Repite verificaciones y publica el artefacto firmado |

Secretos de CI esperados (solo nombres): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`, `FIREBASE_TOKEN`, `FIREBASE_APP_ID_FULL`,
`SUPABASE_ACCESS_TOKEN`, `SUPABASE_PROJECT_REF`, `SUPABASE_DB_PASSWORD` y
`PRODUCTION_SUPABASE_URL`.

La rama `release/*` y el tag `v*` **solo se crean si todas las verificaciones
estan en verde**. No se hace push directo a `main`. Procedimiento completo en
[docs/DESPLIEGUE.md](docs/DESPLIEGUE.md).

## Ramas

- `main`: versiones estables (tag `v*`).
- `develop`: integracion continua.
- `feature/*`, `release/*`, `hotfix/*`: trabajo diario segun Git Flow.

Consulta [CONTRIBUTING.md](CONTRIBUTING.md) para el detalle del flujo y las
convenciones (commits convencionales en ingles).

## Documentacion

- [AGENTS.md](AGENTS.md): contexto permanente, reglas de negocio y normas tecnicas.
- [Arquitectura B5](docs/ARQUITECTURA.md): capas, dashboard, functions, RPCs, CI/CD y seguridad.
- [Contratos HTTP](docs/api.md): B3, B4, acciones de `dashboard` y `GET /health`.
- [Modelo de datos](docs/modelo-datos.md): esquema, RLS, RPCs/vistas B5 y derivacion de pendientes.
- [Autenticacion y roles](docs/autenticacion-roles.md): Firebase Auth y permisos.
- [Manual de usuario](docs/MANUAL_USUARIO.md): flujos por rol en Android y dashboard web.
- [Despliegue](docs/DESPLIEGUE.md): staging, produccion, secretos y aprobacion manual.
- [Monitorizacion](docs/MONITOREO.md): health, Crashlytics, Analytics, RLS y rotacion.
- [Rollback](docs/ROLLBACK.md): criterios y procedimientos por capa.
- [Pruebas y piloto B5](docs/B5_PRUEBAS_Y_PILOTO.md): plantilla, cobertura y checklist de tres rutas.
- [Pruebas manuales B4](docs/B4_PRUEBAS_MANUALES.md): entregas, push y idempotencia.
- [Demo](docs/DEMO.md) y [Simulado](docs/SIMULADO.md): guion y alcance de lo simulado.
- [Backend Supabase](backend/supabase/README.md), [Dashboard](dashboard/README.md) y
  [pruebas de carga](load-tests/README.md) (READMEs de componentes con notas historicas; el
  estado actual esta en los documentos de `docs/`).
