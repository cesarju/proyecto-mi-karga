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
```

Buenas practicas:

- Commits pequenos y frecuentes, con una intencion clara.
- No mezclar refactors con funcionalidad.
- Nunca subir secretos, `local.properties`, `google-services.json` ni keystores.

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

## Calidad

Antes de abrir un PR:

```bash
./gradlew ktlintCheck detekt assembleDebug testDebugUnitTest
```

- Todo cambio de logica debe incluir pruebas unitarias.
- Cobertura minima objetivo: **80 %** en `domain` y `data` (JaCoCo configurado;
  la verificacion se activara cuando existan pruebas funcionales).
- No se aceptan warnings nuevos de ktlint/detekt.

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
- [ ] assembleDebug compila
- [ ] Pruebas unitarias pasan
- [ ] Sin secretos en el diff
```

## SQL y migraciones (fase backend)

- SQL en `snake_case`.
- Una migracion por cambio; nunca editar una migracion ya aplicada.
- Toda tabla nueva debe tener RLS habilitado y politicas explicitas.
- TypeScript estricto, sin `any`.

## Reporte de problemas

Usa issues con: contexto, pasos para reproducir, resultado esperado, resultado actual,
version de la app (`BuildConfig.ENVIRONMENT`), dispositivo y logs relevantes.
