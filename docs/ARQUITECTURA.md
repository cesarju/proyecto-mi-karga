# Arquitectura - MiKarga (Fase 1)

## Vision general

MiKarga es una aplicacion Android offline-first con arquitectura MVVM por capas.
El esqueleto actual prepara la estructura para las fases funcionales sin implementar
todavia logica de negocio.

```text
UI (Compose)  ->  ViewModel  ->  Caso de uso (domain)  ->  Repositorio (interfaz)
                                                              |
                                              +---------------+---------------+
                                              |                               |
                                        Room (local)                  Retrofit (Supabase)
```

## Capas

### `ui`

- Pantallas Compose y `ViewModel` por pantalla.
- Estado expuesto con `StateFlow` y recolectado con `collectAsStateWithLifecycle`.
- Navegacion con Navigation Compose (`MiKargaNavHost`).
- Tema Material 3 con paleta corporativa (primario `#1F3864`).

### `domain`

- Modelos puros de Kotlin (`Rol`, `Posicion`).
- Contratos de repositorio (`PosicionRepository`).
- Casos de uso (`ObtenerRolesUseCase`).
- Sin dependencias de Android: es la capa mas testeable.

### `data`

- `local`: Room (`MiKargaDatabase`, `PosicionDao`, entidades).
- `remote`: Retrofit (`MiKargaApi`) con kotlinx.serialization.
- `repository`: implementaciones que traducen entre entidades, DTOs y modelos de dominio.

### `di`

- Modulos Hilt: `NetworkModule`, `DatabaseModule`, `RepositoryModule`.

### `core`

- Constantes globales de sincronizacion, GPS y base de datos.

## Decisiones de la fase 1

| Decision | Motivo |
| --- | --- |
| Kotlin + Compose | Stack solicitado; UI declarativa y testeable |
| Hilt con KSP | Inyeccion de dependencias compatible con Kotlin 2.2 |
| Room + WorkManager | Base del enfoque offline-first |
| kotlinx.serialization | Serializacion multiplataforma y sin reflexion |
| BuildConfig para claves | Evita secretos en el repositorio |
| Build type `staging` | Permite instalar staging en paralelo (`applicationId` con sufijo) |
| JaCoCo no bloqueante | Aun no hay cobertura funcional; se activara en fases posteriores |

## Estructura de paquetes

```text
bo.umsa.mikarga
├── MiKargaApplication.kt
├── MainActivity.kt
├── core/            AppConstants
├── data/
│   ├── local/       MiKargaDatabase, dao, entity
│   ├── remote/      MiKargaApi, DTOs
│   └── repository/  PosicionRepositoryImpl
├── di/              NetworkModule, DatabaseModule, RepositoryModule
├── domain/
│   ├── model/       Rol, Posicion
│   ├── repository/  PosicionRepository
│   └── usecase/     ObtenerRolesUseCase
└── ui/
    ├── navigation/  Destinos, MiKargaNavHost
    ├── screens/     home/HomeScreen, home/HomeViewModel
    └── theme/       Color, Type, Theme
```

## Siguientes pasos arquitectonicos

1. Autenticacion con Supabase y navegacion por rol.
2. Sincronizacion offline-first con WorkManager y resolucion de conflictos.
3. Modulos de pedidos, cargas, rutas y entregas con sus casos de uso.
4. Edge Functions para calculo de rutas y validacion de capacidad.
5. Dashboard React para logistica y administracion.
