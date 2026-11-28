# MiKarga

Aplicacion Android de gestion logistica, geolocalizacion y rutas dinamicas para la
distribucion de productos lacteos. Caso de estudio: **PIL Andina S.A.**, La Paz y El Alto, Bolivia.

> **Estado: Fase A3 - cierre del prototipo (flavor `demo`).**
> Flujo completo simulado: pedido -> carga -> ruta optimizada -> entrega con
> evidencia e incidencias -> recepcion de tienda -> historial y reportes.
> Backend, GPS continuo y push real quedan documentados en
> [docs/SIMULADO.md](docs/SIMULADO.md).

## Stack

| Capa | Tecnologia |
| --- | --- |
| App Android | Kotlin, Jetpack Compose, Material 3, MVVM, Hilt, Retrofit/OkHttp, kotlinx.serialization, Room, WorkManager, Navigation Compose, Coroutines/Flow, Timber |
| Backend | Supabase (PostgreSQL con RLS, Edge Functions en TypeScript/Deno, Storage) |
| Servicios Google/Firebase | Google Maps SDK, Fused Location Provider, Firebase Auth, Cloud Messaging, App Distribution y Crashlytics (modo full) |
| Dashboard | React + Supabase JS (fase futura) |
| Calidad | ktlint, detekt, JaCoCo (80 % en domain y data), GitHub Actions |

## Cuentas de demostracion

El flavor `demo` usa autenticacion y datos falsos en memoria. Cualquier
contrasena no vacia es valida.

| Usuario | Rol | Que puede hacer |
| --- | --- | --- |
| `admin` | `admin` | Todo: cargas, supervision, entregas, historial, reportes y usuarios |
| `logistica` | `logistics` | Pedidos, cargas, rutas, incidencias, historial y reportes |
| `jquispe` | `driver` | Ver su carga, recorrido, simulator y registrar entregas |
| `tienda_sopocachi` | `store` | Crear pedidos y confirmar recepcion de los suyos |

Otros conductores sembrados para senales/supervision: `jramirez` (`uid_driver_002`) y
`cmamani` (`uid_driver_003`).

## Estructura del monorepo

```text
.
├── app/
│   ├── src/main/java/bo/umsa/mikarga/
│   │   ├── domain/         # modelos, reglas, repositorios, servicios y casos de uso
│   │   ├── ui/             # Compose, navegacion, ViewModels y tema
│   │   └── di/             # modulo Hilt de produccion
│   ├── src/demo/java/bo/umsa/mikarga/
│   │   ├── data/fake/      # repositorios falsos, motor de rutas y simulador
│   │   └── di/             # DemoRepositoryModule (bindings del flavor demo)
│   └── src/testDemo/       # pruebas unitarias del flavor demo
├── backend/supabase/       # migraciones SQL, Edge Functions y pruebas del backend
├── dashboard/              # dashboard web (fase futura)
├── docs/                   # documentacion tecnica, guion de demo y alcance simulado
├── load-tests/             # pruebas de carga
├── .github/workflows/      # CI y release por tag
├── AGENTS.md               # contexto permanente del proyecto
└── CONTRIBUTING.md         # flujo de trabajo y convenciones
```

## Requisitos

- JDK 17 (el proyecto compila con Java 17; usar Java 25 rompe la configuracion de AGP)
- Android SDK con **API 36** y Build Tools 36
- Android Studio (Ladybug o superior recomendado)
- Gradle se ejecuta mediante el wrapper incluido (`./gradlew`)

Si tu equipo tiene several JDK, en PowerShell fija Java 17 antes de Gradle:

```powershell
$env:JAVA_HOME = "C:\Users\$env:USERNAME\.jdks\jbr-17.0.14"
```

## Configuracion local

1. Copia `local.properties.example` a `local.properties`.
2. Completa `sdk.dir` con la ruta de tu SDK.
3. Para el flavor `demo` no hacen falta secretos: `MAPS_API_KEY` puede quedar vacio
   y el mapa usa un fallback textual.
4. Para el modo full, completa `SUPABASE_URL`, `SUPABASE_ANON_KEY` y las claves de
   Firebase. Se inyectan en `BuildConfig` y en el manifiesto; **nunca** se versionan.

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
./gradlew ktlintCheck                       # Estilo de codigo
./gradlew detekt                            # Analisis estatico
./gradlew assembleDemoDebug                 # APK demoDebug (el que usa el CI)
./gradlew testDemoDebugUnitTest             # Pruebas unitarias del flavor demo
./gradlew jacocoDebugUnitTestReport         # Reporte de cobertura demoDebug
./gradlew jacocoTestCoverageVerification -PenableCoverageVerification  # Umbral 80 %
```

Una verificacion completa local (la misma que hace el CI):

```bash
./gradlew ktlintCheck detekt assembleDemoDebug testDemoDebugUnitTest
```

## CI y release

- `.github/workflows/ci.yml`: en `push` a `main`, `develop`, `feature/**` y
  `release/**`, y en `pull_request` a `develop`/`main`, ejecuta ktlint, detekt,
  `assembleDemoDebug` y `testDemoDebugUnitTest`. Sube el APK
  `app-demo-debug.apk` como artefacto `mikarga-demo-debug` y los reportes.
- `.github/workflows/release.yml`: al crear un tag `v*` (por ejemplo
  `v1.0.0-demo`), repite la verificacion, renombra el APK con el tag y lo adjunta
  a una GitHub Release con notas autogeneradas.

Procedimiento de cierre de fase (Git Flow):

```bash
git checkout develop
git merge --ff-only feature/a3-cierre-prototipo
git checkout -b release/1.0.0-demo develop
# verificar en verde
git checkout main
git merge --ff-only release/1.0.0-demo
git tag v1.0.0-demo
git push origin main develop --tags
```

No se hace push directo a `main`; el tag solo se crea si compila y pasan las pruebas.

## Capturas (marcadores para la defensa)

Reemplazar estos marcadores por capturas reales antes de la exposicion:

- `docs/capturas/01-login-por-rol.png`
- `docs/capturas/02-pedido-y-carga.png`
- `docs/capturas/03-ruta-optimizada-y-simulador.png`
- `docs/capturas/04-entrega-parcial-evidencia-incidencia.png`
- `docs/capturas/05-notificaciones-y-recepcion.png`
- `docs/capturas/06-reportes.png`
- `docs/capturas/07-ci-y-release.png`

## Ramas

- `main`: versiones estables (tag `v*`).
- `develop`: integracion continua.
- `feature/*`, `release/*`, `hotfix/*`: trabajo diario segun Git Flow.

Consulta [CONTRIBUTING.md](CONTRIBUTING.md) para el detalle del flujo y las convenciones.

## Documentacion

- [AGENTS.md](AGENTS.md): contexto permanente, reglas de negocio y normas tecnicas.
- [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md): capas y decisiones de la fase 1.
- [docs/autenticacion-roles.md](docs/autenticacion-roles.md): autenticacion y roles.
- [docs/modelo-datos.md](docs/modelo-datos.md): esquema y RLS del backend.
- [docs/DEMO.md](docs/DEMO.md): guion de demostracion de 5 a 7 minutos.
- [docs/SIMULADO.md](docs/SIMULADO.md): que es real, que se simula y como pasa a full.
- [backend/supabase/README.md](backend/supabase/README.md): estructura del backend.
- [dashboard/README.md](dashboard/README.md): estado del dashboard.
- [load-tests/README.md](load-tests/README.md): plan de pruebas de carga.

## Proximas fases

Backend Supabase real, autenticacion Firebase, GPS continuo, trafico real, FCM,
dashboard web y App Distribution/Crashlytics.
