# Backend Supabase - MiKarga

Estructura del backend en Supabase.

```text
backend/supabase/
├── migrations/   # Migraciones SQL versionadas (una por cambio)
├── functions/    # Edge Functions en TypeScript/Deno
└── tests/        # Pruebas de las funciones y de las politicas RLS
```

## Estado actual (Fase 1)

Solo estructura; no hay migraciones ni funciones implementadas.

## Reglas

- Toda tabla nueva debe tener **RLS habilitado** y politicas explicitas por rol.
- SQL en `snake_case`.
- Una migracion por cambio; **nunca** editar una migracion ya aplicada.
- TypeScript estricto, sin `any`.
- La clave de Google Maps de servidor vive **solo** en las Edge Functions.
- Los secretos se configuran como variables de entorno de Supabase, nunca en el repo.

## Convencion de nombres

```text
migrations/20260101000000_create_pedidos.sql
functions/optimizar-ruta/index.ts
tests/rls_pedidos.test.sql
```

## Comandos previstos

```bash
supabase init
supabase db reset
supabase functions serve
supabase test db
```

La CLI de Supabase se instalara en la fase de backend.
