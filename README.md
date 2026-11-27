# MiKarga

Aplicacion Android de gestion logistica, geolocalizacion y rutas dinamicas para la
distribucion de productos lacteos. Caso de estudio: **PIL Andina S.A.**, La Paz y El Alto, Bolivia.

> **Estado: Fase 2 - autenticacion y control de acceso por roles.**
> Login con correo o nombre de usuario, recuperacion de contrasena, sesion segura,
> navegacion por rol y gestion de usuarios por el administrador. Las secciones de
> negocio siguen siendo placeholders.

## Stack

| Capa | Tecnologia |
| --- | --- |
| App Android | Kotlin, Jetpack Compose, Material 3, MVVM, Hilt, Retrofit/OkHttp, kotlinx.serialization, Room, WorkManager, Navigation Compose, Coroutines/Flow, Timber |
| Backend | Supabase (PostgreSQL con RLS, Edge Functions en TypeScript/Deno, Storage) |
| Servicios Google | Firebase Auth, Cloud Messaging, App Distribution, Crashlytics; Google Maps SDK y Fused Location Provider |
| Dashboard | React + Supabase JS (pendiente) |
| Calidad | ktlint, detekt, JaCoCo (80 % en domain y data), GitHub Actions |

## Estructura del monorepo

```text
.
├── app/                      # Aplicacion Android (Kotlin + Compose)
├── backend/supabase/         # Migraciones SQL, Edge Functions y pruebas del backend
├── dashboard/                # Dashboard web (fase futura)
├── docs/                     # Documentacion tecnica
├── load-tests/               # Pruebas de carga
├── .github/workflows/        # Integracion continua
├── AGENTS.md                 # Contexto permanente del proyecto
└── CONTRIBUTING.md           # Flujo de trabajo y convenciones
```

## Requisitos

- JDK 17 (el proyecto compila con Java 17; el JDK 21 de Android Studio tambien funciona)
- Android SDK con **API 36** y Build Tools 36
- Android Studio (Ladybug o superior recomendado)
- Gradle se ejecuta mediante el wrapper incluido (`./gradlew`)

## Configuracion local

1. Copia `local.properties.example` a `local.properties`.
2. Completa `sdk.dir` con la ruta de tu SDK.
3. Completa `SUPABASE_URL`, `SUPABASE_ANON_KEY` y `MAPS_API_KEY` cuando esten disponibles.
4. Para autenticacion, completa las claves de Firebase (`FIREBASE_API_KEY`,
   `FIREBASE_PROJECT_ID`, `FIREBASE_APP_ID`, `FIREBASE_SENDER_ID`).
   Las claves se inyectan en `BuildConfig` y en el manifiesto; **nunca** se versionan.

```properties
sdk.dir=C:/Users/TU_USUARIO/AppData/Local/Android/Sdk
SUPABASE_URL=
SUPABASE_ANON_KEY=
MAPS_API_KEY=
FIREBASE_API_KEY=
FIREBASE_PROJECT_ID=
FIREBASE_APP_ID=
FIREBASE_SENDER_ID=
```

## Comandos

```bash
./gradlew ktlintCheck          # Estilo de codigo
./gradlew detekt               # Analisis estatico
./gradlew assembleDebug        # APK debug
./gradlew assembleStaging      # APK staging (applicationId .staging)
./gradlew testDebugUnitTest    # Pruebas unitarias
./gradlew jacocoDebugUnitTestReport       # Reporte de cobertura
./gradlew jacocoTestCoverageVerification -PenableCoverageVerification  # Verifica 80 % (aun no bloqueante)
```

## Ramas

- `main`: versiones estables.
- `develop`: integracion continua.
- `feature/*`, `release/*`, `hotfix/*`: trabajo diario segun Git Flow.

Consulta [CONTRIBUTING.md](CONTRIBUTING.md) para el detalle del flujo y las convenciones.

## Documentacion

- [AGENTS.md](AGENTS.md): contexto permanente, reglas de negocio y normas tecnicas.
- [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md): capas y decisiones de la fase 1.
- [docs/autenticacion-roles.md](docs/autenticacion-roles.md): autenticacion, roles,
  Edge Functions y prueba manual de la fase 2.
- [backend/supabase/README.md](backend/supabase/README.md): estructura del backend.
- [dashboard/README.md](dashboard/README.md): estado del dashboard.
- [load-tests/README.md](load-tests/README.md): plan de pruebas de carga.

## Proximas fases

Pedidos, cargas y capacidad, rutas con Vecino Mas Cercano, seguimiento GPS,
entregas con evidencia, incidencias, reportes y dashboard.
