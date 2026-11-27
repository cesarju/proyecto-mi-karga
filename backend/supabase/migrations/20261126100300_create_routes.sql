-- MiKarga - Rutas y paradas.

create table public.routes (
    id uuid primary key default gen_random_uuid(),
    load_id uuid not null references public.loads (id) on delete cascade,
    status public.route_status not null default 'planned',
    version integer not null default 1 check (version > 0),
    total_km numeric(10, 2) not null default 0 check (total_km >= 0),
    started_at timestamptz,
    finished_at timestamptz,
    created_at timestamptz not null default now(),
    check (finished_at is null or started_at is null or finished_at >= started_at)
);

comment on table public.routes is 'Ruta calculada para una carga; version aumenta con cada recalculo.';

create table public.route_stops (
    id uuid primary key default gen_random_uuid(),
    route_id uuid not null references public.routes (id) on delete cascade,
    store_id uuid not null references public.stores (id),
    seq integer not null check (seq > 0),
    eta timestamptz,
    status public.stop_status not null default 'pending',
    created_at timestamptz not null default now(),
    unique (route_id, seq)
);

comment on table public.route_stops is 'Paradas ordenadas de una ruta (orden del Vecino Mas Cercano).';
