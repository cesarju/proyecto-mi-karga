-- MiKarga - Migracion B1: alineacion con el dominio actual y reglas de negocio.
-- Esta migracion es aditiva/correctiva; no modifica el contenido de las migraciones ya aplicadas.

-- ---------------------------------------------------------------------------
-- 1. Enums que faltaban frente a los modelos de dominio de la app.
-- ---------------------------------------------------------------------------
alter type public.order_status add value if not exists 'rejected';
alter type public.order_status add value if not exists 'delivery_failed';
alter type public.order_status add value if not exists 'received';
alter type public.incident_severity add value if not exists 'critical';

-- ---------------------------------------------------------------------------
-- 2. Columnas presentes en el dominio y ausentes en el esquema.
--    external_id conserva los identificadores legibles del prototipo demo.
-- ---------------------------------------------------------------------------
alter table public.products
    add column if not exists price_bs numeric(10, 2) not null default 0
        constraint products_price_bs_check check (price_bs >= 0);

alter table public.orders
    add column if not exists external_id text constraint orders_external_id_key unique,
    add column if not exists approved_at timestamptz,
    add column if not exists received_at timestamptz;

alter table public.loads
    add column if not exists external_id text constraint loads_external_id_key unique;

alter table public.routes
    add column if not exists external_id text constraint routes_external_id_key unique;

-- ---------------------------------------------------------------------------
-- 3. Historial de cargas (EventoCarga del dominio).
-- ---------------------------------------------------------------------------
create table if not exists public.load_events (
    id uuid primary key default gen_random_uuid(),
    load_id uuid not null references public.loads (id) on delete cascade,
    status public.load_status not null,
    detail text not null default '',
    created_at timestamptz not null default now()
);

create index if not exists load_events_load_created_idx
    on public.load_events (load_id, created_at);

alter table public.load_events enable row level security;

drop policy if exists load_events_admin_select on public.load_events;
create policy load_events_admin_select on public.load_events
    for select to authenticated
    using (public.current_role() = 'admin');

drop policy if exists load_events_logistics_select on public.load_events;
create policy load_events_logistics_select on public.load_events
    for select to authenticated
    using (public.current_role() = 'logistics');

drop policy if exists load_events_driver_select on public.load_events;
create policy load_events_driver_select on public.load_events
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.loads l
            where l.id = load_events.load_id
              and l.driver_id = public.current_uid()
        )
    );

revoke all on function public.current_uid() from public;
revoke all on function public.current_role() from public;
revoke all on function public.current_store_id() from public;

-- ---------------------------------------------------------------------------
-- 4. Una sola carga activa por vehiculo y por conductor.
--    El dominio considera activas pending, prepared, assigned e in_transit.
--    Se reemplazan los indices parciales anteriores ( assigned/in_transit ).
-- ---------------------------------------------------------------------------
drop index if exists public.loads_unique_active_vehicle_idx;
create unique index loads_unique_active_vehicle_idx
    on public.loads (vehicle_id)
    where status in ('pending', 'prepared', 'assigned', 'in_transit');

drop index if exists public.loads_unique_active_driver_idx;
create unique index loads_unique_active_driver_idx
    on public.loads (driver_id)
    where status in ('pending', 'prepared', 'assigned', 'in_transit');

-- ---------------------------------------------------------------------------
-- 5. Transiciones validas del estado de carga (MaquinaEstadosCarga).
-- ---------------------------------------------------------------------------
create or replace function public.enforce_load_status_transition()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_origen public.load_status := old.status;
    v_destino public.load_status := new.status;
begin
    if v_destino is distinct from v_origen
       and not (
            (v_origen = 'pending' and v_destino in ('prepared', 'cancelled'))
            or (v_origen = 'prepared' and v_destino in ('assigned', 'cancelled'))
            or (v_origen = 'assigned' and v_destino in ('in_transit', 'cancelled'))
            or (v_origen = 'in_transit' and v_destino in ('completed', 'cancelled'))
       )
    then
        raise exception 'Transicion de carga invalida: % -> %', v_origen, v_destino
            using errcode = 'check_violation';
    end if;

    return new;
end;
$$;

drop trigger if exists loads_enforce_status_transition on public.loads;
create trigger loads_enforce_status_transition
    before update of status on public.loads
    for each row execute function public.enforce_load_status_transition();

create or replace function public.record_load_status_event()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    if new.status is distinct from old.status then
        insert into public.load_events (load_id, status, detail)
        values (new.id, new.status, coalesce(new.external_id, ''));
    end if;
    return new;
end;
$$;

drop trigger if exists loads_record_status_event on public.loads;
create trigger loads_record_status_event
    after update of status on public.loads
    for each row execute function public.record_load_status_event();

revoke all on function public.enforce_load_status_transition() from public;
revoke all on function public.record_load_status_event() from public;

-- ---------------------------------------------------------------------------
-- 6. Capacidad: los pedidos cancelados/rechazados no consumen capacidad y
--    cambios de peso del producto o de capacidad del vehiculo se validan.
-- ---------------------------------------------------------------------------
create or replace function public.load_total_weight_kg(p_load_id uuid)
returns numeric
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select coalesce(sum(oi.qty * p.weight_kg), 0)::numeric
    from public.orders o
    join public.order_items oi on oi.order_id = o.id
    join public.products p on p.id = oi.product_id
    -- Se compara como texto para poder usar valores recien agregados al enum.
    where o.load_id = p_load_id
      and o.status::text not in ('cancelled', 'rejected', 'delivery_failed');
$$;

create or replace function public.enforce_capacity_on_products()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_load record;
begin
    for v_load in
        select distinct o.load_id
        from public.order_items oi
        join public.orders o on o.id = oi.order_id
        where oi.product_id = new.id
          and o.load_id is not null
    loop
        perform public.check_load_capacity(v_load.load_id);
    end loop;
    return new;
end;
$$;

create or replace function public.enforce_capacity_on_vehicles()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_load record;
begin
    for v_load in select id from public.loads where vehicle_id = new.id
    loop
        perform public.check_load_capacity(v_load.id);
    end loop;
    return new;
end;
$$;

drop trigger if exists products_enforce_capacity on public.products;
create trigger products_enforce_capacity
    after update of weight_kg on public.products
    for each row execute function public.enforce_capacity_on_products();

drop trigger if exists vehicles_enforce_capacity on public.vehicles;
create trigger vehicles_enforce_capacity
    after update of capacity_kg on public.vehicles
    for each row execute function public.enforce_capacity_on_vehicles();

revoke all on function public.enforce_capacity_on_products() from public;
revoke all on function public.enforce_capacity_on_vehicles() from public;

-- ---------------------------------------------------------------------------
-- 7. Storage: RLS explicita y lectura de evidencias por la tienda implicada.
-- ---------------------------------------------------------------------------
alter table storage.objects enable row level security;

drop policy if exists evidences_store_select on storage.objects;
create policy evidences_store_select on storage.objects
    for select to authenticated
    using (
        bucket_id = 'evidences'
        and public.current_role() = 'store'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            where d.id::text = (storage.foldername(name))[1]
              and rs.store_id = public.current_store_id()
        )
    );
