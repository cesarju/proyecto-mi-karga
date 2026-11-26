# AGENTS.md - Contexto permanente del proyecto MiKarga

Este archivo define el contexto que debe respetarse en todas las fases del proyecto.

## Proyecto

**MiKarga** es una aplicacion Android de gestion logistica, geolocalizacion y rutas
dinamicas para la distribucion de productos lacteos.

Caso de estudio: **PIL Andina S.A.**, La Paz y El Alto, Bolivia.

## Stack tecnologico

- **Android:** Kotlin, Jetpack Compose, Material 3, MVVM, Hilt, Retrofit, Room,
  WorkManager, Fused Location Provider, Google Maps SDK.
- **Backend:** Supabase (PostgreSQL con RLS, Edge Functions en TypeScript/Deno, Storage).
- **Firebase:** Auth, Cloud Messaging, App Distribution, Crashlytics.
- **Dashboard:** React + Supabase JS.

## Roles del sistema

- `admin`
- `logistics`
- `driver`
- `store`

La interfaz y los permisos dependen del rol autenticado.

## Flujo central del negocio

1. **Pedido:** la tienda solicita y logistica aprueba.
2. **Carga:** se asigna conductor y vehiculo; se valida la capacidad.
3. **Ruta:** se define el orden de visita con el algoritmo de Vecino Mas Cercano.
4. **Entrega:** completa o parcial, con incidencias y evidencia.

## Reglas clave de negocio

- Un vehiculo y un conductor no pueden tener dos cargas activas al mismo tiempo.
- La capacidad de la carga no puede superar la capacidad del vehiculo.
- El conductor solo ve sus propias cargas.
- La tienda solo puede confirmar sus propios pedidos.
- El GPS se comparte solo durante un recorrido activo, cada 30 segundos (configurable).
- Se considera **cambio relevante** cuando:
  - hay un desvio mayor a 300 m en 2 posiciones consecutivas,
  - se registra una incidencia de severidad alta,
  - logistica modifica la carga.
- El recalculo de ruta solo reordena las paradas pendientes y debe responder en
  **<= 5 s (p95)**.
- La app es **offline-first**: escribe en Room y WorkManager sincroniza posiciones y
  confirmaciones de entrega.

## Seguridad

- Solo HTTPS.
- Ningun secreto en el repositorio.
- La clave de Google Maps de servidor vive solo en las Edge Functions.
- RLS habilitado en todas las tablas de Supabase.

## Normas de codigo

- Kotlin con ktlint y detekt.
- Clases en `PascalCase`; funciones en `camelCase`; constantes en `MAYUSCULAS_CON_GUION_BAJO`.
- Cada pantalla tiene su ViewModel.
- La UI nunca accede a red ni a la base de datos directamente.
- SQL en `snake_case`; una migracion por cambio; nunca se edita una migracion aplicada.
- TypeScript estricto, sin `any`.

## Calidad

- Todo cambio de logica incluye pruebas unitarias.
- Cobertura minima: **80 %** en `domain` y `data`.

## Git

- Git Flow (`main`, `develop`, `feature/*`, `release/*`, `hotfix/*`).
- Commits convencionales (`feat`, `fix`, `docs`, `test`, `refactor`, `chore`) en ingles.
- Mensajes pequenos y frecuentes.
- Nunca hacer push directo a `main`.

## Trabajo por fases

- Cada fase se solicita por separado.
- No implementar funcionalidades de fases futuras.
- Al terminar una fase: compilar, ejecutar pruebas, hacer commit y resumir que se hizo
  y que falta.
