-- MiKarga - Flota, cargas y pedidos.

create table public.vehicles (
    id uuid primary key default gen_random_uuid(),
    plate text not null unique,
    model text not null,
    capacity_kg numeric(10, 3) not null check (capacity_kg > 0),
    features text[] not null default '{}',
    status public.vehicle_status not null default 'available',
    created_at timestamptz not null default now()
);

comment on table public.vehicles is 'Vehiculos de reparto y su capacidad de carga.';

create table public.loads (
    id uuid primary key default gen_random_uuid(),
    vehicle_id uuid not null references public.vehicles (id),
    driver_id text not null references public.users (id),
    status public.load_status not null default 'pending',
    created_at timestamptz not null default now()
);

comment on table public.loads is 'Cargas asignadas a un vehiculo y un conductor.';

create table public.orders (
    id uuid primary key default gen_random_uuid(),
    store_id uuid not null references public.stores (id),
    load_id uuid references public.loads (id) on delete set null,
    status public.order_status not null default 'requested',
    requested_by text not null references public.users (id),
    approved_by text references public.users (id),
    created_at timestamptz not null default now()
);

comment on table public.orders is 'Pedidos de las tiendas; logistica los aprueba y asigna a una carga.';

create table public.order_items (
    id uuid primary key default gen_random_uuid(),
    order_id uuid not null references public.orders (id) on delete cascade,
    product_id uuid not null references public.products (id),
    qty integer not null check (qty > 0),
    created_at timestamptz not null default now(),
    unique (order_id, product_id)
);

comment on table public.order_items is 'Detalle de productos y cantidades de cada pedido.';
