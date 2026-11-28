-- MiKarga FASE B4: sincronizacion idempotente de entregas, cierre automatico
-- de la carga, confirmacion de tienda, evidencias y notificaciones push.
-- Aditivo: no se editan migraciones ya aplicadas.

-- ---------------------------------------------------------------------------
-- 1. Idempotencia y rutas de evidencia
-- ---------------------------------------------------------------------------
alter table public.deliveries add column if not exists client_id uuid;
alter table public.deliveries add column if not exists evidence_path text;
alter table public.deliveries add column if not exists signature_path text;

create unique index if not exists deliveries_client_id_uidx
    on public.deliveries (client_id)
    where client_id is not null;

alter table public.incidents add column if not exists client_id uuid;
create unique index if not exists incidents_client_id_uidx
    on public.incidents (client_id)
    where client_id is not null;

-- Identificador estable de la parada para el dispositivo (offline-first).
alter table public.route_stops add column if not exists external_id text;
update public.route_stops set external_id = id::text where external_id is null;
create unique index if not exists route_stops_external_id_uidx
    on public.route_stops (external_id)
    where external_id is not null;

-- ---------------------------------------------------------------------------
-- 2. Buzon de notificaciones (solo service_role lee y envia)
-- ---------------------------------------------------------------------------
create table if not exists public.notification_outbox (
    id uuid primary key default gen_random_uuid(),
    user_id text,
    title text not null,
    body text not null,
    screen text not null,
    entity_id text,
    data jsonb not null default '{}'::jsonb,
    status text not null default 'pending'
        check (status in ('pending', 'sent', 'failed')),
    attempts integer not null default 0,
    error text,
    created_at timestamptz not null default now(),
    sent_at timestamptz
);

create index if not exists notification_outbox_pending_idx
    on public.notification_outbox (status, created_at);

alter table public.notification_outbox enable row level security;
-- Sin politicas para anon/authenticated: solo service role.

-- ---------------------------------------------------------------------------
-- 3. Reglas de negocio: cierre automatico y estados derivados
-- ---------------------------------------------------------------------------
create or replace function public.b4_close_load_if_done(p_route_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_load_id uuid;
    v_pendientes integer;
begin
    select r.load_id into v_load_id from public.routes r where r.id = p_route_id;
    if v_load_id is null then
        return;
    end if;
    select count(*) into v_pendientes
      from public.route_stops rs
     where rs.route_id = p_route_id
       and rs.status not in ('completed', 'failed', 'skipped');
    if v_pendientes > 0 then
        return;
    end if;

    update public.routes
       set status = 'completed', finished_at = coalesce(finished_at, now())
     where id = p_route_id and status <> 'completed';

    update public.loads
       set status = 'completed'
     where id = v_load_id and status = 'in_transit';

    update public.vehicles v
       set status = 'available'
      from public.loads l
     where l.id = v_load_id and l.vehicle_id = v.id and l.status = 'completed';
end;
$$;

/** Al confirmar una entrega se actualizan parada y pedidos de esa tienda. */
create or replace function public.b4_apply_delivery_states(p_delivery_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_entrega public.deliveries;
    v_route_id uuid;
    v_load_id uuid;
    v_store_id uuid;
    v_estado text;
begin
    select * into v_entrega from public.deliveries d where d.id = p_delivery_id;
    if v_entrega.id is null then
        return;
    end if;
    select rs.route_id, rs.store_id into v_route_id, v_store_id
      from public.route_stops rs
     where rs.id = v_entrega.route_stop_id;
    if v_route_id is null then
        return;
    end if;
    select r.load_id into v_load_id from public.routes r where r.id = v_route_id;
    v_estado := v_entrega.status::text;

    update public.route_stops
       set status = (case when v_estado = 'failed' then 'failed' else 'completed' end)::public.stop_status
     where id = v_entrega.route_stop_id;

    if v_entrega.client_id is not null then
        update public.orders o
           set status = case
                   when v_estado = 'failed' then 'delivery_failed'
                   when exists (
                       select 1 from public.delivery_items di
                        where di.delivery_id = v_entrega.id and di.qty_pending > 0
                   ) then 'partial'
                   else 'delivered'
               end::public.order_status
         where o.load_id = v_load_id
           and o.store_id = v_store_id
           and o.status in ('approved', 'loaded', 'delivered', 'partial', 'delivery_failed');
    end if;

    perform public.b4_close_load_if_done(v_route_id);
end;
$$;

create or replace function public.b4_sync_delivery_states()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    perform public.b4_apply_delivery_states(new.id);
    return new;
end;
$$;

drop trigger if exists b4_deliveries_sync_states on public.deliveries;
create trigger b4_deliveries_sync_states
    after insert or update of status on public.deliveries
    for each row execute function public.b4_sync_delivery_states();

-- ---------------------------------------------------------------------------
-- 4. RPC de entrega idempotente (usado por la Edge Function con service role)
-- ---------------------------------------------------------------------------
create or replace function public.b4_apply_delivery(
    p_driver_id text,
    p_client_id uuid,
    p_stop_id text,
    p_status text,
    p_items jsonb,
    p_received_by text default null,
    p_evidence_path text default null,
    p_signature_path text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_jwt_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
    v_conductor public.users;
    v_parada public.route_stops;
    v_ruta public.routes;
    v_carga_id uuid;
    v_existente public.deliveries;
    v_entrega_id uuid;
    v_duplicado boolean := false;
    v_item jsonb;
    v_item_id uuid;
    v_orden_id uuid;
    v_producto_id uuid;
begin
    if p_client_id is null or nullif(btrim(p_stop_id), '') is null
       or p_status not in ('completed', 'partial', 'failed') then
        raise exception 'VALIDACION: entrega invalida.' using errcode = 'check_violation';
    end if;

    select * into v_conductor from public.users u where u.id = p_driver_id;
    if v_conductor.id is null or v_conductor.role <> 'driver' then
        raise exception 'PERMISO_DENEGADO: el conductor no existe.'
            using errcode = 'insufficient_privilege';
    end if;
    if v_jwt_role <> 'service_role' and public.current_uid() is distinct from p_driver_id then
        raise exception 'PERMISO_DENEGADO: no puede entregar por otro conductor.'
            using errcode = 'insufficient_privilege';
    end if;

    select * into v_existente from public.deliveries d where d.client_id = p_client_id;
    if found then
        return jsonb_build_object(
            'id', v_existente.id,
            'duplicate', true,
            'status', v_existente.status::text
        );
    end if;

    select rs.* into v_parada
      from public.route_stops rs
     where rs.id::text = p_stop_id or rs.external_id = p_stop_id;
    if v_parada.id is null then
        raise exception 'NO_ENCONTRADO: no se encontro la parada.' using errcode = 'foreign_key_violation';
    end if;
    select r.* into v_ruta from public.routes r where r.id = v_parada.route_id;
    select l.id into v_carga_id from public.loads l where l.id = v_ruta.load_id;
    if v_carga_id is null then
        raise exception 'NO_ENCONTRADO: no se encontro la carga.' using errcode = 'foreign_key_violation';
    end if;
    if not exists (
        select 1 from public.loads l
         where l.id = v_ruta.load_id and l.driver_id = p_driver_id
    ) then
        raise exception 'PERMISO_DENEGADO: la parada no pertenece a este conductor.'
            using errcode = 'insufficient_privilege';
    end if;

    insert into public.deliveries (
        route_stop_id, status, client_id, evidence_url, signature_url,
        received_by, evidence_path, signature_path
    )
    values (
        v_parada.id, p_status::public.delivery_status, p_client_id,
        p_evidence_path, p_signature_path, p_received_by,
        p_evidence_path, p_signature_path
    )
    returning id into v_entrega_id;

    for v_item in select value from jsonb_array_elements(coalesce(p_items, '[]'::jsonb)) as t(value) loop
        v_item_id := nullif(v_item ->> 'order_item_id', '')::uuid;
        v_orden_id := nullif(v_item ->> 'order_id', '')::uuid;
        v_producto_id := nullif(v_item ->> 'product_id', '')::uuid;
        if v_item_id is null then
            select oi.id into v_item_id
              from public.order_items oi
             where oi.order_id = v_orden_id and oi.product_id = v_producto_id;
        end if;
        if v_item_id is null then
            raise exception 'VALIDACION: item de entrega no resoluble.' using errcode = 'check_violation';
        end if;
        insert into public.delivery_items (delivery_id, order_item_id, qty_delivered, qty_pending)
        values (
            v_entrega_id, v_item_id,
            coalesce((v_item ->> 'qty_delivered')::integer, 0),
            coalesce((v_item ->> 'qty_pending')::integer, 0)
        )
        on conflict (delivery_id, order_item_id) do update
            set qty_delivered = excluded.qty_delivered,
                qty_pending = excluded.qty_pending;
    end loop;

    -- Los items ya estan persistidos: recalcula estados con cantidades reales.
    perform public.b4_apply_delivery_states(v_entrega_id);
    return jsonb_build_object('id', v_entrega_id, 'duplicate', v_duplicado, 'status', p_status);
end;
$$;

revoke all on function public.b4_apply_delivery(text, uuid, text, text, jsonb, text, text, text)
    from public, anon, authenticated;
grant execute on function public.b4_apply_delivery(text, uuid, text, text, jsonb, text, text, text)
    to service_role;

-- ---------------------------------------------------------------------------
-- 5. Incidencias idempotentes
-- ---------------------------------------------------------------------------
create or replace function public.b4_apply_incident(
    p_driver_id text,
    p_client_id uuid,
    p_route_id text,
    p_type text,
    p_severity text,
    p_description text,
    p_delivery_client_id uuid default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_jwt_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
    v_existente public.incidents;
    v_ruta public.routes;
    v_entrega_id uuid;
    v_incidente_id uuid;
begin
    if p_client_id is null or nullif(btrim(p_type), '') is null
       or nullif(btrim(p_description), '') is null
       or p_severity not in ('low', 'medium', 'high', 'critical') then
        raise exception 'VALIDACION: incidencia invalida.' using errcode = 'check_violation';
    end if;
    select * into v_existente from public.incidents i where i.client_id = p_client_id;
    if found then
        return jsonb_build_object('id', v_existente.id, 'duplicate', true);
    end if;

    select r.* into v_ruta
      from public.routes r
      join public.loads l on l.id = r.load_id
     where (r.id::text = p_route_id or r.external_id = p_route_id)
       and l.driver_id = p_driver_id;
    if v_ruta.id is null then
        raise exception 'PERMISO_DENEGADO: la ruta no pertenece a este conductor.'
            using errcode = 'insufficient_privilege';
    end if;
    if v_jwt_role <> 'service_role' and public.current_uid() is distinct from p_driver_id then
        raise exception 'PERMISO_DENEGADO: no puede reportar por otro conductor.'
            using errcode = 'insufficient_privilege';
    end if;
    if p_delivery_client_id is not null then
        select d.id into v_entrega_id from public.deliveries d where d.client_id = p_delivery_client_id;
    end if;

    insert into public.incidents (
        route_id, delivery_id, driver_id, type, severity, description, client_id
    )
    values (
        v_ruta.id, v_entrega_id, p_driver_id, btrim(p_type),
        p_severity::public.incident_severity, btrim(p_description), p_client_id
    )
    returning id into v_incidente_id;

    return jsonb_build_object('id', v_incidente_id, 'duplicate', false);
end;
$$;

revoke all on function public.b4_apply_incident(text, uuid, text, text, text, text, uuid)
    from public, anon, authenticated;
grant execute on function public.b4_apply_incident(text, uuid, text, text, text, text, uuid)
    to service_role;

-- ---------------------------------------------------------------------------
-- 6. Confirmacion de recepcion por la tienda (RLS + RPC)
-- ---------------------------------------------------------------------------
drop policy if exists orders_store_update on public.orders;
create policy orders_store_update on public.orders
    for update to authenticated
    using (public.current_role() = 'store' and store_id = public.current_store_id())
    with check (
        public.current_role() = 'store'
        and store_id = public.current_store_id()
        and status in ('requested', 'delivered', 'partial')
    );

create or replace function public.b4_store_confirm(
    p_order_id text,
    p_received_by text,
    p_store_id uuid default null,
    p_uid text default null
)
returns public.orders
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_pedido public.orders;
    v_tienda uuid := coalesce(p_store_id, public.current_store_id());
    v_jwt_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
begin
    if v_jwt_role <> 'service_role' then
        if public.current_role() <> 'store' or v_tienda is null then
            raise exception 'PERMISO_DENEGADO: solo una tienda confirma recepciones.'
                using errcode = 'insufficient_privilege';
        end if;
        if p_uid is not null and p_uid <> public.current_uid() then
            raise exception 'PERMISO_DENEGADO: no puede confirmar por otra tienda.'
                using errcode = 'insufficient_privilege';
        end if;
    elsif v_tienda is null then
        raise exception 'PERMISO_DENEGADO: falta la tienda.'
            using errcode = 'insufficient_privilege';
    end if;
    select o.* into v_pedido
      from public.orders o
     where o.id::text = p_order_id or o.external_id = p_order_id;
    if v_pedido.id is null or v_pedido.store_id <> v_tienda then
        raise exception 'PERMISO_DENEGADO: el pedido no pertenece a esta tienda.'
            using errcode = 'insufficient_privilege';
    end if;
    if v_pedido.status not in ('delivered', 'partial') then
        raise exception 'TRANSICION_INVALIDA: el pedido aun no fue entregado.'
            using errcode = 'check_violation';
    end if;
    if nullif(btrim(coalesce(p_received_by, '')), '') is null then
        raise exception 'VALIDACION: se requiere quien recibe.' using errcode = 'check_violation';
    end if;

    update public.orders
       set status = 'received', received_at = now()
     where id = v_pedido.id;

    update public.deliveries d
       set received_by = btrim(p_received_by)
      from public.route_stops rs
      join public.routes r on r.id = rs.route_id
     where d.route_stop_id = rs.id
       and r.load_id = v_pedido.load_id
       and rs.store_id = v_pedido.store_id;

    return (select o from public.orders o where o.id = v_pedido.id);
end;
$$;

revoke all on function public.b4_store_confirm(text, text, uuid, text)
    from public, anon, authenticated;
grant execute on function public.b4_store_confirm(text, text, uuid, text) to authenticated;
grant execute on function public.b4_store_confirm(text, text, uuid, text) to service_role;

-- ---------------------------------------------------------------------------
-- 7. Tokens FCM: registro, actualizacion y borrado solo del propio usuario
-- ---------------------------------------------------------------------------
create or replace function public.b4_device_token_upsert(
    p_token text,
    p_user_id text default null
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_usuario text := coalesce(p_user_id, public.current_uid());
    v_jwt_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
begin
    if v_jwt_role <> 'service_role' and v_usuario is distinct from public.current_uid() then
        raise exception 'PERMISO_DENEGADO: no puede registrar tokens de otro usuario.'
            using errcode = 'insufficient_privilege';
    end if;
    if v_usuario is null or nullif(btrim(coalesce(p_token, '')), '') is null then
        raise exception 'VALIDACION: token invalido.' using errcode = 'check_violation';
    end if;
    delete from public.device_tokens
     where user_id = v_usuario and fcm_token <> btrim(p_token);
    insert into public.device_tokens (user_id, fcm_token)
    values (v_usuario, btrim(p_token))
    on conflict (fcm_token) do update set user_id = excluded.user_id;
end;
$$;

create or replace function public.b4_device_token_delete(
    p_token text,
    p_user_id text default null
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_usuario text := coalesce(p_user_id, public.current_uid());
    v_jwt_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
begin
    if v_jwt_role <> 'service_role' and v_usuario is distinct from public.current_uid() then
        raise exception 'PERMISO_DENEGADO: no puede borrar tokens de otro usuario.'
            using errcode = 'insufficient_privilege';
    end if;
    delete from public.device_tokens
     where user_id = v_usuario and fcm_token = btrim(coalesce(p_token, ''));
end;
$$;

revoke all on function public.b4_device_token_upsert(text, text) from public, anon;
revoke all on function public.b4_device_token_delete(text, text) from public, anon;
grant execute on function public.b4_device_token_upsert(text, text) to authenticated;
grant execute on function public.b4_device_token_delete(text, text) to authenticated;
grant execute on function public.b4_device_token_upsert(text, text) to service_role;
grant execute on function public.b4_device_token_delete(text, text) to service_role;

-- ---------------------------------------------------------------------------
-- 8. Supervisión de conductores con recorrido activo (polling corto)
-- ---------------------------------------------------------------------------
create or replace function public.b4_active_drivers()
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rol text := public.current_role()::text;
begin
    if v_rol not in ('logistics', 'admin', 'service_role') then
        raise exception 'PERMISO_DENEGADO: solo supervision puede ver conductores activos.'
            using errcode = 'insufficient_privilege';
    end if;

    return coalesce((
        select jsonb_agg(
                   jsonb_build_object(
                       'driverId', u.id,
                       'driverName', u.name,
                       'loadId', coalesce(l.external_id, l.id::text),
                       'routeId', coalesce(r.external_id, r.id::text),
                       'version', r.version,
                       'nextStopId', coalesce(rs.external_id, rs.id::text),
                       'nextStoreId', coalesce(s.external_id, s.id::text),
                       'eta', rs.eta
                   )
                   order by u.name
               )
          from public.loads l
          join public.users u on u.id = l.driver_id and u.role = 'driver' and u.active
          join public.routes r on r.load_id = l.id and r.status = 'in_progress'
          join lateral (
              select rs.*
                from public.route_stops rs
               where rs.route_id = r.id
                 and rs.status in ('pending', 'arrived')
               order by rs.seq
               limit 1
          ) rs on true
          left join public.stores s on s.id = rs.store_id
         where l.status = 'in_transit'
    ), '[]'::jsonb);
end;
$$;

revoke all on function public.b4_active_drivers() from public, anon, authenticated;
grant execute on function public.b4_active_drivers() to authenticated;
grant execute on function public.b4_active_drivers() to service_role;

-- ---------------------------------------------------------------------------
-- 9. Triggers que alimentan el buzon de notificaciones
-- ---------------------------------------------------------------------------
create or replace function public.b4_notify_load_assigned()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if new.status = 'assigned' and (tg_op = 'INSERT' or old.status is distinct from new.status) then
        insert into public.notification_outbox (user_id, title, body, screen, entity_id, data)
        select l.driver_id,
               'Nueva carga asignada',
               'Tienes una carga asignada. Revisa tu ruta.',
               'RUTA',
               coalesce(l.external_id, l.id::text),
               jsonb_build_object('kind', 'load_assigned', 'loadId', coalesce(l.external_id, l.id::text))
          from public.loads l
         where l.id = new.id;
    end if;
    return new;
end;
$$;

drop trigger if exists b4_loads_notify_assigned on public.loads;
create trigger b4_loads_notify_assigned
    after insert or update of status on public.loads
    for each row execute function public.b4_notify_load_assigned();

create or replace function public.b4_notify_incident()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    if new.severity in ('high', 'critical') then
        insert into public.notification_outbox (user_id, title, body, screen, entity_id, data)
        select u.id,
               'Incidencia de severidad alta',
               new.type || ': ' || new.description,
               'INCIDENCIAS',
               new.id::text,
               jsonb_build_object('kind', 'critical_incident', 'incidentId', new.id::text)
          from public.users u
         where u.role in ('logistics', 'admin') and u.active;
    end if;
    return new;
end;
$$;

drop trigger if exists b4_incidents_notify on public.incidents;
create trigger b4_incidents_notify
    after insert on public.incidents
    for each row execute function public.b4_notify_incident();

create or replace function public.b4_notify_recalculation()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_conductor text;
    v_carga text;
begin
    if new.reason in ('critical_recalculation', 'eta_shift', 'deviation',
                      'high_severity_incident', 'load_change') then
        select l.driver_id, coalesce(l.external_id, l.id::text)
          into v_conductor, v_carga
          from public.routes r
          join public.loads l on l.id = r.load_id
         where r.id = new.route_id;

        if v_conductor is not null then
            insert into public.notification_outbox (user_id, title, body, screen, entity_id, data)
            values (
                v_conductor,
                'Ruta recalculada',
                'La ruta cambio; revisa el nuevo orden de visitas.',
                'RUTA',
                v_carga,
                jsonb_build_object('kind', 'critical_recalculation', 'version', new.new_version)
            );
        end if;
        insert into public.notification_outbox (user_id, title, body, screen, entity_id, data)
        select u.id,
               'Recalculo critico en ruta',
               'Razon: ' || new.reason || '. Version ' || new.new_version || '.',
               'SUPERVISION',
               new.route_id::text,
               jsonb_build_object('kind', 'critical_recalculation', 'version', new.new_version)
          from public.users u
         where u.role in ('logistics', 'admin') and u.active;
    end if;
    return new;
end;
$$;

drop trigger if exists b4_route_updates_notify on public.route_updates;
create trigger b4_route_updates_notify
    after insert on public.route_updates
    for each row execute function public.b4_notify_recalculation();

-- El conductor sube evidencia solo dentro de su propia carpeta; el delivery
-- client_id se usa como subcarpeta para evitar colisiones entre dispositivos.
drop policy if exists b4_evidences_driver_own_folder_insert on storage.objects;
create policy b4_evidences_driver_own_folder_insert on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'evidences'
        and public.current_role() = 'driver'
        and (storage.foldername(name))[1] = public.current_uid()
    );

revoke all on function public.b4_close_load_if_done(uuid) from public, anon, authenticated;
revoke all on function public.b4_apply_delivery_states(uuid) from public, anon, authenticated;
revoke all on function public.b4_sync_delivery_states() from public, anon, authenticated;
