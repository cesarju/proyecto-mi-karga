-- MiKarga - Migracion B2 (continuacion): el conductor tambien cierra su propia
-- entrega y su carga. Estas dos funciones reemplazan a las de la migracion
-- anterior para no editar una migracion ya aplicada.

-- El conductor puede registrar el resultado de un pedido de SU carga.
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
        if v_rol = 'driver' then
            if not exists (
                select 1 from public.loads l
                where l.id = v_order.load_id and l.driver_id = public.current_uid()
            ) then
                raise exception 'PERMISO_DENEGADO: el conductor solo entrega pedidos de su carga.'
                    using errcode = 'insufficient_privilege';
            end if;
        elsif v_rol is distinct from 'logistics' then
            raise exception 'PERMISO_DENEGADO: solo logistica o el conductor de la carga pueden cambiar la entrega.'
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

-- El conductor puede iniciar y completar unicamente su propia carga.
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
        if v_load.driver_id <> public.current_uid() then
            raise exception 'PERMISO_DENEGADO: el conductor solo opera su propia carga.'
                using errcode = 'insufficient_privilege';
        end if;
        if not (
            (v_origen = 'assigned' and p_status = 'in_transit')
            or (v_origen = 'in_transit' and p_status = 'completed')
        ) then
            raise exception 'PERMISO_DENEGADO: transicion de carga no permitida al conductor.'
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
