-- MiKarga - Enums del dominio.
-- Una migracion por tema; no editar migraciones ya aplicadas.

create type public.user_role as enum (
    'admin',
    'logistics',
    'driver',
    'store'
);

create type public.store_type as enum (
    'store',
    'supermarket',
    'distributor'
);

create type public.order_status as enum (
    'requested',
    'approved',
    'loaded',
    'delivered',
    'partial',
    'cancelled'
);

create type public.vehicle_status as enum (
    'available',
    'assigned',
    'out_of_service'
);

create type public.load_status as enum (
    'pending',
    'prepared',
    'assigned',
    'in_transit',
    'completed',
    'cancelled'
);

create type public.route_status as enum (
    'planned',
    'in_progress',
    'completed',
    'cancelled'
);

create type public.stop_status as enum (
    'pending',
    'arrived',
    'completed',
    'failed',
    'skipped'
);

create type public.delivery_status as enum (
    'completed',
    'partial',
    'failed'
);

create type public.incident_severity as enum (
    'low',
    'medium',
    'high'
);
