-- MiKarga - Seguimiento GPS, recalculos, notificaciones y auditoria.

create table public.vehicle_positions (
    id uuid primary key default gen_random_uuid(),
    route_id uuid not null references public.routes (id) on delete cascade,
    driver_id text not null references public.users (id),
    lat double precision not null check (lat between -90 and 90),
    lng double precision not null check (lng between -180 and 180),
    speed numeric(6, 2) check (speed is null or speed >= 0),
    recorded_at timestamptz not null,
    received_at timestamptz not null default now(),
    client_id uuid not null unique
);

comment on table public.vehicle_positions is 'Posiciones GPS; client_id garantiza insercion idempotente.';

create table public.route_updates (
    id uuid primary key default gen_random_uuid(),
    route_id uuid not null references public.routes (id) on delete cascade,
    reason text not null,
    new_version integer not null check (new_version > 0),
    calc_ms integer not null check (calc_ms >= 0),
    created_at timestamptz not null default now()
);

comment on table public.route_updates is 'Registro de recalculos de ruta y su tiempo de calculo.';

create table public.device_tokens (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.users (id) on delete cascade,
    fcm_token text not null unique,
    created_at timestamptz not null default now()
);

comment on table public.device_tokens is 'Tokens de Firebase Cloud Messaging por usuario.';

create table public.audit_log (
    id uuid primary key default gen_random_uuid(),
    user_id text references public.users (id) on delete set null,
    action text not null,
    entity text not null,
    created_at timestamptz not null default now()
);

comment on table public.audit_log is 'Bitacora de acciones relevantes del sistema.';
