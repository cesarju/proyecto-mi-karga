-- MiKarga - Migracion B2: operaciones de negocio atomicas expuestas por PostgREST.
-- No modifica migraciones aplicadas. Las funciones usan el rol del JWT para
-- autorizar y hacen todas las validaciones dentro de una sola transaccion.

-- ---------------------------------------------------------------------------
-- 1. Identificadores legibles del dominio tambien en catalogos.
-- ---------------------------------------------------------------------------
alter table public.products
    add column if not exists external_id text constraint products_external_id_key unique;
alter table public.stores
    add column if not exists external_id text constraint stores_external_id_key unique;
alter table public.vehicles
    add column if not exists external_id text constraint vehicles_external_id_key unique;

update public.products set external_id = id::text where external_id is null;
update public.stores set external_id = id::text where external_id is null;
update public.vehicles set external_id = id::text where external_id is null;

-- ---------------------------------------------------------------------------
-- 2. Asignacion transaccional de una carga.
--    Valida permiso, pedidos aprobados y completos, capacidad, doble asignacion
--    y estado del vehiculo; crea la carga, asocia pedidos y cambia el vehiculo.
-- ---------------------------------------------------------------------------
create or replace function public.b2_load_assign(
    p_order_ids text[],
    p_vehicle_id text,
    p_driver_id text,
    p_external_id text default null
)
returns public.loads
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
    v_vehicle uuid;
    v_driver text;
    v_capacity numeric;
    v_vehicle_status text;
    v_driver_role text;
    v_driver_active boolean;
    v_order_ids uuid[];
    v_load_id uuid;
    v_weight numeric;
    v_bad_orders integer;
    v_external text;
begin
    if v_rol is null or v_rol not in ('logistics', 'admin') then
        raise exception 'PERMISO_DENEGADO: solo logistica puede asignar cargas.'
            using errcode = 'insufficient_privilege';
    end if;
    if p_order_ids is null or cardinality(p_order_ids) = 0 then
        raise exception 'VALIDACION: selecciona al menos un pedido aprobado.'
            using errcode = 'check_violation';
    end if;
    if (select count(*) from unnest(p_order_ids) pid) <>
       (select count(*) from (select distinct pid from unnest(p_order_ids) pid) d) then
        raise exception 'VALIDACION: hay pedidos repetidos en la carga.'
            using errcode = 'check_violation';
    end if;

    select v.id, v.capacity_kg, v.status::text
    into v_vehicle, v_capacity, v_vehicle_status
    from public.vehicles v
    where v.id::text = p_vehicle_id or v.external_id = p_vehicle_id
    for update;

    if v_vehicle is null then
        raise exception 'NO_ENCONTRADO: el vehiculo seleccionado no existe.'
            using errcode = 'foreign_key_violation';
    end if;

    -- Serializa las asignaciones que competen por el mismo vehiculo o conductor.
    perform pg_advisory_xact_lock(hashtextextended(v_vehicle::text, 0));

    select u.id, u.role::text, u.active
    into v_driver, v_driver_role, v_driver_active
    from public.users u
    where u.id = p_driver_id
    for update;

    if v_driver is null or v_driver_role <> 'driver' or not v_driver_active then
        raise exception 'VALIDACION: selecciona un conductor activo.'
            using errcode = 'check_violation';
    end if;
    perform pg_advisory_xact_lock(hashtextextended(v_driver, 1));

    -- La doble asignacion se comprueba antes que el estado del vehiculo para que
    -- el error devuelto identifique la causa real (vehiculo/conductor ocupado).
    if exists (
        select 1 from public.loads l
        where l.vehicle_id = v_vehicle
          and l.status in ('pending', 'prepared', 'assigned', 'in_transit')
    ) then
        raise exception 'DOBLE_ASIGNACION: el vehiculo ya tiene una carga activa.'
            using errcode = 'unique_violation';
    end if;
    if exists (
        select 1 from public.loads l
        where l.driver_id = v_driver
          and l.status in ('pending', 'prepared', 'assigned', 'in_transit')
    ) then
        raise exception 'DOBLE_ASIGNACION: el conductor ya tiene una carga activa.'
            using errcode = 'unique_violation';
    end if;

    if v_vehicle_status <> 'available' then
        raise exception 'VEHICULO_NO_DISPONIBLE: el vehiculo no esta disponible.'
            using errcode = 'check_violation';
    end if;

    select array_agg(o.id order by pid.ord)
    into v_order_ids
    from unnest(p_order_ids) with ordinality as pid(pid, ord)
    join public.orders o on o.id::text = pid.pid or o.external_id = pid.pid;

    if coalesce(array_length(v_order_ids, 1), 0) <> cardinality(p_order_ids) then
        raise exception 'NO_ENCONTRADO: uno de los pedidos seleccionados no existe.'
            using errcode = 'foreign_key_violation';
    end if;

    perform 1 from public.orders where id = any(v_order_ids) order by id for update;

    select count(*)
    into v_bad_orders
    from public.orders o
    where o.id = any(v_order_ids)
      and (o.status::text <> 'approved'
           or o.load_id is not null
           or not exists (select 1 from public.order_items oi where oi.order_id = o.id));

    if v_bad_orders > 0 then
        raise exception
            'CARGAS_INCOMPLETAS: todos los pedidos deben estar aprobados, sin asignar y tener productos.'
            using errcode = 'check_violation';
    end if;

    select coalesce(sum(oi.qty * p.weight_kg), 0)
    into v_weight
    from public.order_items oi
    join public.products p on p.id = oi.product_id
    where oi.order_id = any(v_order_ids);

    if v_weight <= 0 then
        raise exception 'CARGAS_INCOMPLETAS: la carga no tiene peso para asignar.'
            using errcode = 'check_violation';
    end if;
    if v_weight > v_capacity then
        raise exception 'CAPACIDAD_EXCEDIDA: la carga pesa % kg y el vehiculo admite % kg.',
            v_weight, v_capacity
            using errcode = 'check_violation';
    end if;

    v_external := coalesce(nullif(p_external_id, ''), 'car-' || replace(gen_random_uuid()::text, '-', ''));

    insert into public.loads (external_id, vehicle_id, driver_id, status)
    values (v_external, v_vehicle, v_driver, 'pending')
    returning id into v_load_id;

    update public.loads set status = 'prepared' where id = v_load_id;
    update public.loads set status = 'assigned' where id = v_load_id;

    update public.orders
    set load_id = v_load_id,
        approved_by = coalesce(approved_by, public.current_uid()),
        approved_at = coalesce(approved_at, now())
    where id = any(v_order_ids);

    update public.vehicles set status = 'assigned' where id = v_vehicle;

    perform public.check_load_capacity(v_load_id);

    return (select l from public.loads l where l.id = v_load_id);
end;
$$;

-- ---------------------------------------------------------------------------
-- 3. Creacion de pedidos por la tienda autenticada.
-- ---------------------------------------------------------------------------
create or replace function public.b2_order_create(
    p_store_id text,
    p_items jsonb,
    p_external_id text default null
)
returns public.orders
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
    v_store uuid;
    v_order_id uuid;
    v_external text;
    v_item jsonb;
    v_product uuid;
    v_qty integer;
begin
    if v_rol is distinct from 'store' then
        raise exception 'PERMISO_DENEGADO: solo las tiendas pueden crear pedidos.'
            using errcode = 'insufficient_privilege';
    end if;
    if p_store_id is distinct from public.current_store_id()::text then
        raise exception 'PERMISO_DENEGADO: la tienda solo puede crear sus propios pedidos.'
            using errcode = 'insufficient_privilege';
    end if;
    if p_items is null or jsonb_array_length(p_items) = 0 then
        raise exception 'VALIDACION: agrega al menos un producto al pedido.'
            using errcode = 'check_violation';
    end if;

    select s.id into v_store from public.stores s where s.id::text = p_store_id or s.external_id = p_store_id;
    if v_store is null then
        raise exception 'NO_ENCONTRADO: la tienda no existe.' using errcode = 'foreign_key_violation';
    end if;

    v_external := coalesce(nullif(p_external_id, ''), 'ped-' || replace(gen_random_uuid()::text, '-', ''));

    insert into public.orders (external_id, store_id, status, requested_by)
    values (v_external, v_store, 'requested', public.current_uid())
    returning id into v_order_id;

    for v_item in select value from jsonb_array_elements(p_items)
    loop
        v_qty := (v_item ->> 'qty')::integer;
        if v_qty is null or v_qty <= 0 then
            raise exception 'VALIDACION: la cantidad debe ser mayor a cero.' using errcode = 'check_violation';
        end if;
        select p.id into v_product
        from public.products p
        where p.id::text = v_item ->> 'productId' or p.external_id = v_item ->> 'productId';
        if v_product is null or not exists (select 1 from public.products p where p.id = v_product and p.active) then
            raise exception 'VALIDACION: el producto seleccionado no esta activo.' using errcode = 'check_violation';
        end if;
        insert into public.order_items (order_id, product_id, qty)
        values (v_order_id, v_product, v_qty)
        on conflict (order_id, product_id) do update set qty = excluded.qty;
    end loop;

    return (select o from public.orders o where o.id = v_order_id);
end;
$$;

-- ---------------------------------------------------------------------------
-- 4. Actualizacion de pedidos con reglas por rol.
--    La tienda NUNCA puede aprobar; logistica aprueba/rechaza y ajusta items.
-- ---------------------------------------------------------------------------
create or replace function public.b2_order_update(
    p_order_id text,
    p_status text,
    p_items jsonb default null,
    p_approved_at timestamptz default null,
    p_received_at timestamptz default null
)
returns public.orders
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
    v_order public.orders;
    v_item jsonb;
    v_product uuid;
    v_qty integer;
begin
    select o.* into v_order
    from public.orders o
    where o.id::text = p_order_id or o.external_id = p_order_id
    for update;

    if v_order.id is null then
        raise exception 'NO_ENCONTRADO: no se encontro el pedido.' using errcode = 'foreign_key_violation';
    end if;

    if p_items is not null then
        if v_rol is distinct from 'logistics' or v_order.status::text <> 'requested' then
            raise exception 'PERMISO_DENEGADO: solo logistica puede ajustar solicitudes.'
                using errcode = 'insufficient_privilege';
        end if;
        delete from public.order_items oi where oi.order_id = v_order.id;
        for v_item in select value from jsonb_array_elements(p_items)
        loop
            v_qty := (v_item ->> 'qty')::integer;
            if v_qty is null or v_qty <= 0 then
                raise exception 'VALIDACION: la cantidad debe ser mayor a cero.' using errcode = 'check_violation';
            end if;
            select p.id into v_product
            from public.products p
            where p.id::text = v_item ->> 'productId' or p.external_id = v_item ->> 'productId';
            if v_product is null then
                raise exception 'VALIDACION: el producto seleccionado no existe.' using errcode = 'check_violation';
            end if;
            insert into public.order_items (order_id, product_id, qty)
            values (v_order.id, v_product, v_qty);
        end loop;
    end if;

    if p_status = 'approved' or p_status = 'rejected' then
        if v_rol = 'store' then
            raise exception 'PERMISO_DENEGADO: la tienda no puede aprobar sus propios pedidos.'
                using errcode = 'insufficient_privilege';
        end if;
        if v_rol is distinct from 'logistics' or v_order.status::text <> 'requested' then
            raise exception 'VALIDACION: el pedido ya fue revisado o el rol no puede aprobarlo.'
                using errcode = 'check_violation';
        end if;
        update public.orders
        set status = p_status::public.order_status,
            approved_by = public.current_uid(),
            approved_at = coalesce(p_approved_at, now())
        where id = v_order.id;
    elsif p_status = 'received' then
        if v_rol is distinct from 'store' or v_order.store_id <> public.current_store_id() then
            raise exception 'PERMISO_DENEGADO: solo la tienda puede confirmar sus propios pedidos.'
                using errcode = 'insufficient_privilege';
        end if;
        if v_order.status::text not in ('delivered', 'partial', 'delivery_failed') then
            raise exception 'VALIDACION: el pedido todavia no fue entregado.' using errcode = 'check_violation';
        end if;
        update public.orders
        set status = 'received', received_at = coalesce(p_received_at, now())
        where id = v_order.id;
    elsif p_status in ('delivered', 'partial', 'delivery_failed', 'cancelled') then
        if v_rol is distinct from 'logistics' then
            raise exception 'PERMISO_DENEGADO: solo logistica puede cambiar el estado de entrega.'
                using errcode = 'insufficient_privilege';
        end if;
        if v_order.status::text not in ('approved', 'loaded') then
            raise exception 'VALIDACION: transicion de pedido invalida.' using errcode = 'check_violation';
        end if;
        update public.orders set status = p_status::public.order_status where id = v_order.id;
    elsif p_status is distinct from v_order.status::text then
        raise exception 'VALIDACION: estado de pedido no soportado.' using errcode = 'check_violation';
    end if;

    return (select o from public.orders o where o.id = v_order.id);
end;
$$;

-- ---------------------------------------------------------------------------
-- 5. Transiciones de carga validadas en servidor.
-- ---------------------------------------------------------------------------
create or replace function public.b2_load_status(
    p_load_id text,
    p_status text
)
returns public.loads
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
    v_load public.loads;
    v_origen text;
    v_valida boolean;
begin
    select l.* into v_load
    from public.loads l
    where l.id::text = p_load_id or l.external_id = p_load_id
    for update;

    if v_load.id is null then
        raise exception 'NO_ENCONTRADO: no se encontro la carga.' using errcode = 'foreign_key_violation';
    end if;
    v_origen := v_load.status::text;

    if v_rol = 'driver' then
        if v_load.driver_id <> public.current_uid() or not (v_origen = 'assigned' and p_status = 'in_transit') then
            raise exception 'PERMISO_DENEGADO: el conductor solo inicia su propia carga asignada.'
                using errcode = 'insufficient_privilege';
        end if;
    elsif v_rol is null or v_rol not in ('logistics', 'admin') then
        raise exception 'PERMISO_DENEGADO: no puede cambiar el estado de la carga.'
            using errcode = 'insufficient_privilege';
    end if;

    v_valida :=
        (v_origen = 'pending' and p_status in ('prepared', 'cancelled'))
        or (v_origen = 'prepared' and p_status in ('assigned', 'cancelled'))
        or (v_origen = 'assigned' and p_status in ('in_transit', 'cancelled'))
        or (v_origen = 'in_transit' and p_status in ('completed', 'cancelled'))
        or (v_origen = p_status);

    if not v_valida then
        raise exception 'TRANSICION_INVALIDA: no se puede cambiar de % a %.', v_origen, p_status
            using errcode = 'check_violation';
    end if;

    update public.loads set status = p_status::public.load_status where id = v_load.id;

    if p_status in ('completed', 'cancelled') then
        update public.vehicles set status = 'available' where id = v_load.vehicle_id;
    end if;

    return (select l from public.loads l where l.id = v_load.id);
end;
$$;

-- ---------------------------------------------------------------------------
-- 6. Estado de vehiculo. Logistica solo confirma el estado ya aplicado por la
--    asignacion; admin puede gestionar la flota.
-- ---------------------------------------------------------------------------
create or replace function public.b2_vehicle_status(
    p_vehicle_id text,
    p_status text
)
returns public.vehicles
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
    v_vehicle public.vehicles;
begin
    select v.* into v_vehicle
    from public.vehicles v
    where v.id::text = p_vehicle_id or v.external_id = p_vehicle_id
    for update;

    if v_vehicle.id is null then
        raise exception 'NO_ENCONTRADO: no se encontro el vehiculo.' using errcode = 'foreign_key_violation';
    end if;
    if v_rol is distinct from 'admin' and p_status <> v_vehicle.status::text then
        raise exception 'PERMISO_DENEGADO: logistica no cambia directamente el estado del vehiculo.'
            using errcode = 'insufficient_privilege';
    end if;
    if v_rol is null or v_rol not in ('logistics', 'admin') then
        raise exception 'PERMISO_DENEGADO: no puede cambiar el estado del vehiculo.'
            using errcode = 'insufficient_privilege';
    end if;

    update public.vehicles set status = p_status::public.vehicle_status where id = v_vehicle.id;
    return (select v from public.vehicles v where v.id = v_vehicle.id);
end;
$$;

-- Las funciones solo se exponen a sesiones autenticadas.
revoke all on function public.b2_load_assign(text[], text, text, text) from public;
revoke all on function public.b2_order_create(text, jsonb, text) from public;
revoke all on function public.b2_order_update(text, text, jsonb, timestamptz, timestamptz) from public;
revoke all on function public.b2_load_status(text, text) from public;
revoke all on function public.b2_vehicle_status(text, text) from public;

grant execute on function public.b2_load_assign(text[], text, text, text) to authenticated;
grant execute on function public.b2_order_create(text, jsonb, text) to authenticated;
grant execute on function public.b2_order_update(text, text, jsonb, timestamptz, timestamptz) to authenticated;
grant execute on function public.b2_load_status(text, text) to authenticated;
grant execute on function public.b2_vehicle_status(text, text) to authenticated;
