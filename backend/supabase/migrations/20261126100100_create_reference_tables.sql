-- MiKarga - Tablas de referencia: tiendas, usuarios y productos.

create table public.stores (
    id uuid primary key default gen_random_uuid(),
    name text not null,
    type public.store_type not null,
    address text not null,
    lat double precision not null check (lat between -90 and 90),
    lng double precision not null check (lng between -180 and 180),
    active boolean not null default true,
    created_at timestamptz not null default now()
);

comment on table public.stores is 'Tiendas, supermercados y distribuidores atendidos por MiKarga.';

create table public.users (
    id text primary key,
    name text not null,
    username text not null unique,
    email text not null unique,
    role public.user_role not null,
    store_id uuid references public.stores (id) on delete set null,
    active boolean not null default true,
    created_at timestamptz not null default now()
);

comment on table public.users is 'Perfiles de usuario; id es el uid de Firebase Auth.';

create table public.products (
    id uuid primary key default gen_random_uuid(),
    name text not null,
    category text not null,
    unit text not null,
    weight_kg numeric(10, 3) not null check (weight_kg > 0),
    active boolean not null default true,
    created_at timestamptz not null default now()
);

comment on table public.products is 'Catalogo de productos lacteos distribuidos.';
