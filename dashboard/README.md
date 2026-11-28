# Dashboard web - MiKarga

Panel operativo web para **admin** y **logistics**: flota en tiempo real, consulta de
entregas y reportes. React 18 + TypeScript + Vite + Supabase JS + Firebase Auth Web
SDK. Sin MUI ni librerías de gráficos: los gráficos son SVG en línea y los estilos
son CSS plano con apariencia Material.

## Requisitos

- Node.js 20+ y npm 10+.
- Un proyecto de Supabase con la Edge Function `dashboard` desplegada.
- Firebase Authentication con el proveedor **correo/contraseña** habilitado.

## Configuración

```bash
cd dashboard
npm install
cp .env.example .env
# Editar .env con los valores públicos del proyecto
npm run dev
```

Variables (todas `VITE_*`, por lo tanto **públicas y visibles en el bundle**):

| Variable                    | Uso                                  |
| --------------------------- | ------------------------------------ |
| `VITE_SUPABASE_URL`         | URL del proyecto Supabase            |
| `VITE_SUPABASE_ANON_KEY`    | anon key (nunca la service role key) |
| `VITE_FIREBASE_API_KEY`     | API key web de Firebase              |
| `VITE_FIREBASE_AUTH_DOMAIN` | dominio de autenticación             |
| `VITE_FIREBASE_PROJECT_ID`  | ID del proyecto Firebase             |
| `VITE_FIREBASE_APP_ID`      | App ID de la app web                 |

No existe ninguna variable para secretos. El repositorio ignora `.env` y
`.env.*`, excepto `.env.example`.

## Scripts

| Comando                 | Descripción                                                |
| ----------------------- | ---------------------------------------------------------- |
| `npm run dev`           | Servidor de desarrollo                                     |
| `npm run build`         | Typecheck + bundle de producción                           |
| `npm run preview`       | Sirve el bundle generado                                   |
| `npm run typecheck`     | TypeScript estricto (app y config de Vite)                 |
| `npm run lint`          | ESLint flat config (falla con `any` explícito)             |
| `npm run lint:fix`      | ESLint con autocorrección                                  |
| `npm run format`        | Prettier sobre el proyecto                                 |
| `npm run format:check`  | Verificación de formato                                    |
| `npm test -- --run`     | Pruebas unitarias/de componente (Vitest + Testing Library) |
| `npm run test:coverage` | Pruebas con cobertura V8 (mínimo 70 %)                     |

## Arquitectura

```
src/
  api/           contratos tipados, parseo de unknown, cliente y Adaptador Supabase
  auth/          AuthProvider, guard de roles, contexto y hook useAuth
  components/    shell, login, sin acceso y estados de carga/error/vacío
  domain/        transformaciones puras (flota, entregas, reportes, CSV, evidencia)
  features/      páginas Flota, Entregas y Reportes + gráficos SVG
  lib/           inicialización lazy de Firebase y Supabase, lectura de env
  test/          setup de Vitest
```

Flujo de autenticación:

1. Firebase `signInWithEmailAndPassword`.
2. `getIdToken()` se obtiene en el proveedor de tokens antes de cada llamada.
3. `POST dashboard` con `action: "session"` y cabecera
   `Authorization: Bearer <Firebase ID token>`.
4. Solo `role: "admin" | "logistics"` con `active: true` entra al shell.
   `driver` y `store` ven la pantalla «Sin acceso».
5. Un token inválido/vencido provoca logout automático; un `403` muestra
   «Sin acceso» sin cerrar sesión.

Las páginas reciben opcionalmente una interfaz `BoundDashboardApi` por props; por
defecto toman la del contexto. Eso permite probarlas sin red. Todo lo que viene
de la Edge Function se trata como `unknown` y se valida con type guards antes de
entrar a la UI.

**Nota de identidad:** el `uid` del token de Firebase debe coincidir con
`public.users.id`. La Edge Function es la única responsable de resolver el rol
de ese usuario; el dashboard confía en la respuesta validada de `session` y no
intenta inferir permisos desde Firebase.

Filtros de tienda y conductor: las filas de `deliveries` incluyen nombres pero no
identificadores, por lo que esos dos filtros se derivan de las filas ya cargadas y
se aplican localmente. Fecha y estado sí se envían a la Edge Function.

## Contrato de la Edge Function `dashboard`

Todas las llamadas son `POST` a la función `dashboard` con la cabecera
`Authorization: Bearer <ID token>` y un cuerpo JSON con `action`.

| `action`            | Cuerpo                                                                   | Respuesta                                                                                                |
| ------------------- | ------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------- |
| `session`           | `{ action: "session" }`                                                  | `{ uid, role, name, active: true }`                                                                      |
| `fleet`             | `{ action: "fleet" }`                                                    | `{ drivers: FleetDriver[], totals: { active, available, outOfService } }`                                |
| `deliveries`        | `{ action: "deliveries", from?, to?, status?, storeId?, driverId? }`     | `{ deliveries: Delivery[] }`                                                                             |
| `deliveryDetail`    | `{ action: "deliveryDetail", id }`                                       | `{ delivery: DeliveryDetail \| null }`                                                                   |
| `reportSummary`     | `{ action: "reportSummary", from, to }`                                  | `{ summary: { total, completed, pending, partial, failed, distanceKm, durationMinutes, onTime, late } }` |
| `reportPeriods`     | `{ action: "reportPeriods", from, to, bucket?: "day"\|"week"\|"month" }` | `{ periods: Period[] }`                                                                                  |
| `driverPerformance` | `{ action: "driverPerformance", from, to }`                              | `{ drivers: DriverPerformance[] }`                                                                       |

Errores: `{ error: { code, message } }`. Códigos de autenticación/autorización
(`UNAUTHENTICATED`, `SESSION_EXPIRED`, `FORBIDDEN`, `INACTIVE`, HTTP 401/403) se
traducen a logout o pantalla de sin acceso según corresponda.

La API no consume RLS directamente: todas las consultas y decisiones de permisos
ocurren en la Edge Function; el anon key del navegador no otorga acceso a tablas
protegidas. La clave de Google Maps de servidor y cualquier otra clave privada
permanecen exclusivamente en el backend.
