-- MiKarga - Entregas, evidencia e incidencias.

create table public.deliveries (
    id uuid primary key default gen_random_uuid(),
    route_stop_id uuid not null references public.route_stops (id) on delete cascade,
    status public.delivery_status not null,
    evidence_url text,
    signature_url text,
    received_by text,
    created_at timestamptz not null default now(),
    unique (route_stop_id)
);

comment on table public.deliveries is 'Resultado de la entrega en una parada (completa, parcial o fallida).';

create table public.delivery_items (
    id uuid primary key default gen_random_uuid(),
    delivery_id uuid not null references public.deliveries (id) on delete cascade,
    order_item_id uuid not null references public.order_items (id),
    qty_delivered integer not null check (qty_delivered >= 0),
    qty_pending integer not null check (qty_pending >= 0),
    created_at timestamptz not null default now(),
    unique (delivery_id, order_item_id)
);

comment on table public.delivery_items is 'Detalle de cantidades entregadas y pendientes por item.';

create table public.incidents (
    id uuid primary key default gen_random_uuid(),
    route_id uuid not null references public.routes (id) on delete cascade,
    delivery_id uuid references public.deliveries (id) on delete set null,
    driver_id text not null references public.users (id),
    type text not null,
    severity public.incident_severity not null,
    description text not null,
    created_at timestamptz not null default now()
);

comment on table public.incidents is 'Incidencias reportadas durante un recorrido.';
