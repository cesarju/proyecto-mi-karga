-- MiKarga - Reglas de negocio en base de datos.
-- 1. Un vehiculo y un conductor pueden tener como maximo una carga activa.
-- 2. El peso total de los pedidos de una carga no puede superar la capacidad del vehiculo.

-- Cargas activas: assigned o in_transit.
create unique index loads_unique_active_vehicle_idx
    on public.loads (vehicle_id)
    where status in ('assigned', 'in_transit');

create unique index loads_unique_active_driver_idx
    on public.loads (driver_id)
    where status in ('assigned', 'in_transit');

-- Peso total (kg) de los pedidos asignados a una carga.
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
    where o.load_id = p_load_id;
$$;

-- Valida que la carga no exceda la capacidad del vehiculo.
-- Usa un lock por carga para evitar carreras entre inserciones concurrentes.
create or replace function public.check_load_capacity(p_load_id uuid)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_capacity numeric;
    v_weight numeric;
begin
    if p_load_id is null then
        return;
    end if;

    perform pg_advisory_xact_lock(hashtextextended(p_load_id::text, 0));

    select v.capacity_kg
    into v_capacity
    from public.loads l
    join public.vehicles v on v.id = l.vehicle_id
    where l.id = p_load_id;

    if v_capacity is null then
        return;
    end if;

    v_weight := public.load_total_weight_kg(p_load_id);

    if v_weight > v_capacity then
        raise exception
            'Load % exceeds vehicle capacity: % kg > % kg',
            p_load_id, v_weight, v_capacity
            using errcode = 'check_violation';
    end if;
end;
$$;

create or replace function public.enforce_capacity_on_orders()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.check_load_capacity(new.load_id);
    return new;
end;
$$;

create or replace function public.enforce_capacity_on_order_items()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_load_id uuid;
begin
    select o.load_id
    into v_load_id
    from public.orders o
    where o.id = new.order_id;

    perform public.check_load_capacity(v_load_id);
    return new;
end;
$$;

create or replace function public.enforce_capacity_on_loads()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.check_load_capacity(new.id);
    return new;
end;
$$;

create trigger orders_enforce_capacity
    after insert or update of load_id on public.orders
    for each row execute function public.enforce_capacity_on_orders();

create trigger order_items_enforce_capacity
    after insert or update of order_id, product_id, qty on public.order_items
    for each row execute function public.enforce_capacity_on_order_items();

create trigger loads_enforce_capacity
    after update of vehicle_id on public.loads
    for each row execute function public.enforce_capacity_on_loads();

-- Funciones internas: no se exponen a los roles de la API.
revoke all on function public.load_total_weight_kg(uuid) from public;
revoke all on function public.check_load_capacity(uuid) from public;
revoke all on function public.enforce_capacity_on_orders() from public;
revoke all on function public.enforce_capacity_on_order_items() from public;
revoke all on function public.enforce_capacity_on_loads() from public;
