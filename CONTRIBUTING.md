# Contributing - MiKarga

## Idioma

- **Codigo y commits en ingles.**
- **Documentacion en espanol** (README, AGENTS.md, docs, mensajes de PR pueden ser en espanol).

## Git Flow

| Rama | Proposito | Nace de | Integra a |
| --- | --- | --- | --- |
| `main` | Versiones estables / produccion | - | - |
| `develop` | Integracion de features | `main` | `release/*` |
| `feature/<tema>` | Nueva funcionalidad | `develop` | `develop` (PR) |
| `release/<version>` | Preparacion de version | `develop` | `main` y `develop` |
| `hotfix/<tema>` | Correccion urgente | `main` | `main` y `develop` |

Reglas:

1. Nunca hacer push directo a `main` ni a `develop`; todo entra por Pull Request.
2. Un PR debe tener al menos una revision aprobada y el pipeline de CI en verde.
3. Mantener las ramas cortas y actualizadas con `develop` (rebase o merge de `develop`).
4. Borrar la rama despues del merge.
5. La rama `release/*` y el tag `v*` solo se crean cuando **todas** las
   verificaciones (Android, dashboard, backend y piloto) estan en verde.

## Commits convencionales

Formato: `<tipo>(<alcance opcional>): <descripcion en ingles>`

Tipos permitidos: `feat`, `fix`, `docs`, `test`, `refactor`, `chore`, `perf`, `build`, `ci`.

Ejemplos:

```text
feat(auth): add role based navigation
fix(room): avoid duplicate positions on retry
docs(readme): document local.properties setup
test(domain): cover nearest neighbor ordering
chore(ci): cache gradle dependencies
feat(dashboard): add fleet map action
```

Buenas practicas:

- Commits pequenos y frecuentes, con una intencion clara.
- No mezclar refactors con funcionalidad.
- Nunca subir secretos, `local.properties`, `google-services.json`, keystores ni
  `.env.local`.

## Estructura de la app

```text
app/src/main/java/bo/umsa/mikarga/
├── data/        # local (Room), remote (Retrofit), repository (implementaciones)
├── domain/      # model, repository (interfaces), usecase
├── ui/          # pantallas Compose, viewmodels, navegacion, tema
├── di/          # modulos Hilt
└── core/        # utilidades y constantes
```

Reglas de arquitectura:

- La UI **nunca** accede a red ni a la base de datos directamente.
- Cada pantalla tiene su `ViewModel`; el estado se expone con `StateFlow`.
- Los casos de uso viven en `domain` y no dependen de Android.
- Las implementaciones de repositorios viven en `data` y se enlazan con Hilt.
- La app escribe primero en Room; la sincronizacion con WorkManager reenvia el
  mismo `client_id` para garantizar idempotencia.
- El dashboard (`dashboard/`) solo consume `POST /dashboard` con un ID token de
  Firebase; la `service_role` de Supabase nunca entra en el bundle ni en la app.

## Calidad

El proyecto tiene **flavors** (`demo`, `full`), por lo que las tareas
`assembleDebug` y `testDebugUnitTest` **no existen**. Usar siempre el nombre de
la variante.

### Android

```powershell
.\gradlew.bat ktlintCheck detekt
.\gradlew.bat assembleDemoDebug testDemoDebugUnitTest
.\gradlew.bat assembleFullDebug testFullDebugUnitTest
.\gradlew.bat connectedDemoDebugAndroidTest
.\gradlew.bat connectedFullDebugAndroidTest
.\gradlew.bat jacocoDebugUnitTestReport jacocoFullDebugUnitTestReport
.\gradlew.bat jacocoTestCoverageVerification jacocoFullDebugUnitTestCoverageVerification
```

- Todo cambio de logica incluye pruebas unitarias; los flujos criticos de UI
  llevan pruebas Compose/Espresso.
- Cobertura minima obligatoria: **80 % en `domain` y `data`** (JaCoCo).
- El build `fullRelease` compila con R8; verificar ofuscacion y reglas
  `proguard-rules.pro` antes de distribuir.

### Dashboard (Fase B5)

```bash
cd dashboard
npm ci
npm run typecheck
npm run lint
npm run format:check
npm run test -- --run
npm run build
```

- TypeScript estricto, sin `any`.
- Las variables `VITE_*` son publicas: nunca incluir la `service_role` ni claves
  privadas.

### Backend (Fase B5)

```bash
cd backend/supabase/functions
deno fmt --check && deno lint && deno test
deno check dashboard/index.ts health/index.ts
```

```bash
cd backend
supabase db reset && supabase test db
# opcional sin Docker: ./supabase/dev/run_local_checks.ps1
```

- Todo cambio de logica en una Edge Function incluye prueba Deno.
- `health` debe responder `200` con `status: ok` y tiempo ISO 8601; el monitor
  usa timeout de 3 s cada 10 minutos.
- No se aceptan warnings nuevos de ktlint, detekt, ESLint ni Deno lint.

## Pull Requests

Plantilla minima:

```text
## Que cambia
...

## Por que
...

## Como probarlo
...

## Checklist
- [ ] ktlintCheck y detekt pasan
- [ ] Pruebas unitarias demoDebug y fullDebug pasan
- [ ] Pruebas Compose/Espresso (si aplica) ejecutadas
- [ ] Cobertura >= 80 % en domain y data
- [ ] Dashboard: lint, typecheck, test y build pasan
- [ ] Backend: deno fmt/lint/test/check y pruebas SQL pasan
- [ ] Build fullRelease con R8 verificado (si aplica)
- [ ] Sin secretos en el diff
- [ ] Documentacion actualizada (api.md / modelo-datos.md si cambia el contrato)
```

En PRs de B5, adjuntar ademas el estado de los checks de
[docs/B5_PRUEBAS_Y_PILOTO.md](docs/B5_PRUEBAS_Y_PILOTO.md). No marcar pruebas
como aprobadas sin evidencia de ejecucion.

## SQL y migraciones

- SQL en `snake_case`.
- Una migracion por cambio; nunca editar una migracion ya aplicada.
- Toda tabla nueva debe tener RLS habilitado y politicas explicitas.
- TypeScript estricto, sin `any`.
- Las RPCs/vistas B5 se documentan en
  [docs/modelo-datos.md](docs/modelo-datos.md) y sus contratos HTTP en
  [docs/api.md](docs/api.md).

## Reporte de problemas

Usa issues con: contexto, pasos para reproducir, resultado esperado, resultado
actual, version de la app (`BuildConfig.ENVIRONMENT`), dispositivo y logs
relevantes. No incluir tokens, credenciales, URLs firmadas de evidencia ni
coordenadas exactas.
