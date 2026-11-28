-- MiKarga FASE B5: consultas agregadas para el dashboard web.
-- Aditivo: no se editan migraciones ya aplicadas.
--
-- Las Edge Functions verifican el ID token de Firebase y pasan a estos RPC el
-- uid ya verificado. Por eso no se otorgan grants amplios via PostgREST: los
-- RPC son security definer, solo los puede ejecutar service_role y comprueban
-- de forma explicita que el uid este activo y tenga rol admin/logistics en
-- public.users. Las respuesta usan claves camelCase para el dashboard.

-- ---------------------------------------------------------------------------
-- 1. Indices de apoyo a los filtros y ordenes del dashboard
-- ---------------------------------------------------------------------------
create index if not exists b5_deliveries_status_created_idx
    on public.deliveries (status, created_at);

create index if not exists b5_route_stops_status_created_idx
    on public.route_stops (status, created_at);

create index if not exists b5_routes_started_finished_idx
    on public.routes (started_at, finished_at);

create index if not exists b5_loads_status_created_idx
    on public.loads (status, created_at);

create index if not exists b5_incidents_severity_created_idx
    on public.incidents (severity, created_at);

-- ---------------------------------------------------------------------------
-- 2. Autorizacion explicita del uid verificado por la Edge Function
-- ---------------------------------------------------------------------------
create or replace function public.b5_assert_dashboard_access(p_uid text)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_role text;
    v_active boolean;
begin
    select u.role::text, u.active
      into v_role, v_active
      from public.users u
     where u.id = p_uid;

    if v_role is null or v_active is not true or v_role not in ('admin', 'logistics') then
        raise exception 'PERMISO_DENEGADO: se requiere un perfil activo de admin o logistics.'
            using errcode = 'insufficient_privilege';
    end if;
end;
$$;

revoke all on function public.b5_assert_dashboard_access(text) from public, anon, authenticated;
grant execute on function public.b5_assert_dashboard_access(text) to service_role;

-- ---------------------------------------------------------------------------
-- 3. Flota: conductores en recorrido activo y totals por estado de vehiculo
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_fleet(p_uid text)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.b5_assert_dashboard_access(p_uid);

    return jsonb_build_object(
        'drivers', coalesce((
            select jsonb_agg(
                       jsonb_build_object(
                           'driverId', u.id,
                           'driverName', u.name,
                           'vehicleId', v.id::text,
                           'plate', v.plate,
                           'loadId', coalesce(l.external_id, l.id::text),
                           'routeId', coalesce(r.external_id, r.id::text),
                           'version', r.version,
                           'lat', pos.lat,
                           'lng', pos.lng,
                           'speed', pos.speed,
                           'recordedAt', pos.recorded_at,
                           'nextStopId', coalesce(rs.external_id, rs.id::text),
                           'nextStoreName', s.name,
                           'eta', rs.eta
                       )
                       order by u.name, u.id
                   )
              from public.loads l
              join public.users u on u.id = l.driver_id and u.active
              join public.vehicles v on v.id = l.vehicle_id
              join public.routes r on r.load_id = l.id and r.status = 'in_progress'
              left join lateral (
                  select vp.*
                    from public.vehicle_positions vp
                   where vp.route_id = r.id
                   order by vp.recorded_at desc, vp.received_at desc, vp.id desc
                   limit 1
              ) pos on true
              left join lateral (
                  select rsx.*
                    from public.route_stops rsx
                   where rsx.route_id = r.id
                     and rsx.status in ('pending', 'arrived')
                   order by rsx.seq
                   limit 1
              ) rs on true
              left join public.stores s on s.id = rs.store_id
             where l.status = 'in_transit'
        ), '[]'::jsonb),
        'totals', jsonb_build_object(
            'active', (select count(*) from public.vehicles where status = 'assigned'),
            'available', (select count(*) from public.vehicles where status = 'available'),
            'outOfService',
                (select count(*) from public.vehicles where status = 'out_of_service')
        )
    );
end;
$$;

revoke all on function public.b5_dashboard_fleet(text) from public, anon, authenticated;
grant execute on function public.b5_dashboard_fleet(text) to service_role;

-- ---------------------------------------------------------------------------
-- 4. Entregas reales + paradas pendientes como entregas derivadas
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_deliveries(
    p_uid text,
    p_from timestamptz default null,
    p_to timestamptz default null,
    p_status text default null,
    p_store_id uuid default null,
    p_driver_id text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.b5_assert_dashboard_access(p_uid);

    if p_status is not null
       and p_status not in ('pending', 'completed', 'partial', 'failed') then
        raise exception 'VALIDACION: estado de entrega no admitido.'
            using errcode = 'check_violation';
    end if;

    return jsonb_build_object('deliveries', coalesce((
        with eventos as (
            select d.id as id,
                   d.status::text as status,
                   s.name as store_name,
                   ud.name as driver_name,
                   coalesce(l.external_id, l.id::text) as load_id,
                   coalesce(r.external_id, r.id::text) as route_id,
                   rs.seq as seq,
                   rs.eta as eta,
                   d.created_at as created_at,
                   d.evidence_path as evidence_path,
                   d.signature_path as signature_path,
                   d.received_by as received_by,
                   rs.id as stop_id,
                   rs.store_id as store_id,
                   l.driver_id as driver_id
              from public.deliveries d
              join public.route_stops rs on rs.id = d.route_stop_id
              join public.routes r on r.id = rs.route_id
              join public.loads l on l.id = r.load_id
              left join public.stores s on s.id = rs.store_id
              left join public.users ud on ud.id = l.driver_id
            union all
            select rs.id as id,
                   'pending' as status,
                   s.name as store_name,
                   ud.name as driver_name,
                   coalesce(l.external_id, l.id::text) as load_id,
                   coalesce(r.external_id, r.id::text) as route_id,
                   rs.seq as seq,
                   rs.eta as eta,
                   rs.created_at as created_at,
                   null::text as evidence_path,
                   null::text as signature_path,
                   null::text as received_by,
                   rs.id as stop_id,
                   rs.store_id as store_id,
                   l.driver_id as driver_id
              from public.route_stops rs
              join public.routes r on r.id = rs.route_id
              join public.loads l on l.id = r.load_id
              left join public.stores s on s.id = rs.store_id
              left join public.users ud on ud.id = l.driver_id
             where rs.status in ('pending', 'arrived')
               and not exists (
                   select 1 from public.deliveries d2 where d2.route_stop_id = rs.id
               )
        )
        select jsonb_agg(
                   jsonb_build_object(
                       'id', e.id,
                       'status', e.status,
                       'storeName', e.store_name,
                       'driverName', e.driver_name,
                       'loadId', e.load_id,
                       'routeId', e.route_id,
                       'seq', e.seq,
                       'eta', e.eta,
                       'createdAt', e.created_at,
                       'evidencePath', e.evidence_path,
                       'signaturePath', e.signature_path,
                       'receivedBy', e.received_by
                   )
                   order by e.created_at, e.id
               )
          from eventos e
         where (p_from is null or e.created_at >= p_from)
           and (p_to is null or e.created_at <= p_to)
           and (p_status is null or e.status = p_status)
           and (p_store_id is null or e.store_id = p_store_id)
           and (p_driver_id is null or e.driver_id = p_driver_id)
    ), '[]'::jsonb));
end;
$$;

revoke all on function public.b5_dashboard_deliveries(text, timestamptz, timestamptz, text, uuid, text)
    from public, anon, authenticated;
grant execute on function public.b5_dashboard_deliveries(text, timestamptz, timestamptz, text, uuid, text)
    to service_role;

-- ---------------------------------------------------------------------------
-- 5. Detalle de una entrega real o de una parada pendiente (id sintetico)
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_delivery_detail(p_uid text, p_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_entrega jsonb;
    v_stop jsonb;
begin
    perform public.b5_assert_dashboard_access(p_uid);

    select jsonb_build_object(
               'id', d.id,
               'status', d.status::text,
               'storeName', s.name,
               'driverName', ud.name,
               'loadId', coalesce(l.external_id, l.id::text),
               'routeId', coalesce(r.external_id, r.id::text),
               'createdAt', d.created_at,
               'receivedBy', d.received_by,
               'evidencePath', d.evidence_path,
               'signaturePath', d.signature_path,
               'items', coalesce((
                   select jsonb_agg(
                              jsonb_build_object(
                                  'productName', p.name,
                                  'qtyDelivered', di.qty_delivered,
                                  'qtyPending', di.qty_pending
                              )
                              order by p.name, di.id
                          )
                     from public.delivery_items di
                     join public.order_items oi on oi.id = di.order_item_id
                     join public.products p on p.id = oi.product_id
                    where di.delivery_id = d.id
               ), '[]'::jsonb),
               'incidents', coalesce((
                   select jsonb_agg(
                              jsonb_build_object(
                                  'type', i.type,
                                  'severity', i.severity::text,
                                  'description', i.description,
                                  'createdAt', i.created_at
                              )
                              order by i.created_at, i.id
                          )
                     from public.incidents i
                    where i.delivery_id = d.id
               ), '[]'::jsonb)
           )
      into v_entrega
      from public.deliveries d
      join public.route_stops rs on rs.id = d.route_stop_id
      join public.routes r on r.id = rs.route_id
      join public.loads l on l.id = r.load_id
      left join public.stores s on s.id = rs.store_id
      left join public.users ud on ud.id = l.driver_id
     where d.id = p_id;

    if v_entrega is not null then
        return jsonb_build_object('delivery', v_entrega);
    end if;

    -- Una parada pendiente/arrived sin entrega se expone como entrega pending.
    select jsonb_build_object(
               'id', rs.id,
               'status', 'pending',
               'storeName', s.name,
               'driverName', ud.name,
               'loadId', coalesce(l.external_id, l.id::text),
               'routeId', coalesce(r.external_id, r.id::text),
               'createdAt', rs.created_at,
               'receivedBy', null,
               'evidencePath', null,
               'signaturePath', null,
               'items', '[]'::jsonb,
               'incidents', '[]'::jsonb
           )
      into v_stop
      from public.route_stops rs
      join public.routes r on r.id = rs.route_id
      join public.loads l on l.id = r.load_id
      left join public.stores s on s.id = rs.store_id
      left join public.users ud on ud.id = l.driver_id
     where rs.id = p_id
       and rs.status in ('pending', 'arrived')
       and not exists (select 1 from public.deliveries d2 where d2.route_stop_id = rs.id);

    return jsonb_build_object('delivery', v_stop);
end;
$$;

revoke all on function public.b5_dashboard_delivery_detail(text, uuid) from public, anon, authenticated;
grant execute on function public.b5_dashboard_delivery_detail(text, uuid) to service_role;

-- ---------------------------------------------------------------------------
-- 6. Resumen del periodo
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_report_summary(
    p_uid text,
    p_from timestamptz,
    p_to timestamptz
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.b5_assert_dashboard_access(p_uid);

    return jsonb_build_object('summary', (
        with eventos as (
            select d.status::text as status,
                   r.id as route_id,
                   rs.eta as eta,
                   d.created_at as created_at
              from public.deliveries d
              join public.route_stops rs on rs.id = d.route_stop_id
              join public.routes r on r.id = rs.route_id
             where (p_from is null or d.created_at >= p_from)
               and (p_to is null or d.created_at <= p_to)
            union all
            select 'pending' as status,
                   r.id as route_id,
                   rs.eta as eta,
                   rs.created_at as created_at
              from public.route_stops rs
              join public.routes r on r.id = rs.route_id
             where rs.status in ('pending', 'arrived')
               and (p_from is null or rs.created_at >= p_from)
               and (p_to is null or rs.created_at <= p_to)
               and not exists (
                   select 1 from public.deliveries d2 where d2.route_stop_id = rs.id
               )
        ), recorridos as (
            select distinct rt.id, rt.total_km, rt.started_at, rt.finished_at
              from public.routes rt
             where rt.id in (select route_id from eventos)
        )
        select jsonb_build_object(
            'total', (select count(*) from eventos),
            'completed', (select count(*) from eventos where status = 'completed'),
            'pending', (select count(*) from eventos where status = 'pending'),
            'partial', (select count(*) from eventos where status = 'partial'),
            'failed', (select count(*) from eventos where status = 'failed'),
            'distanceKm', coalesce((select round(sum(total_km), 2) from recorridos), 0),
            'durationMinutes', coalesce((
                select round(sum(
                    case when started_at is not null and finished_at is not null
                        then (extract(epoch from (finished_at - started_at)) / 60)::numeric
                        else 0
                    end
                ), 2) from recorridos
            ), 0),
            -- Sin ETA no hay evidencia de retraso: se cuenta como a tiempo.
            'onTime', (
                select count(*) from eventos
                 where status <> 'pending'
                   and (eta is null or created_at <= eta)
            ),
            'late', (
                select count(*) from eventos
                 where status <> 'pending' and eta is not null and created_at > eta
            )
        )
    ));
end;
$$;

revoke all on function public.b5_dashboard_report_summary(text, timestamptz, timestamptz)
    from public, anon, authenticated;
grant execute on function public.b5_dashboard_report_summary(text, timestamptz, timestamptz)
    to service_role;

-- ---------------------------------------------------------------------------
-- 7. Series por dia, semana o mes
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_report_periods(
    p_uid text,
    p_from timestamptz,
    p_to timestamptz,
    p_bucket text default 'day'
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.b5_assert_dashboard_access(p_uid);

    if p_bucket not in ('day', 'week', 'month') then
        raise exception 'VALIDACION: periodo no admitido.' using errcode = 'check_violation';
    end if;

    return jsonb_build_object('periods', coalesce((
        with eventos as (
            select d.status::text as status,
                   r.id as route_id,
                   d.created_at as created_at
              from public.deliveries d
              join public.route_stops rs on rs.id = d.route_stop_id
              join public.routes r on r.id = rs.route_id
             where (p_from is null or d.created_at >= p_from)
               and (p_to is null or d.created_at <= p_to)
            union all
            select 'pending' as status,
                   r.id as route_id,
                   rs.created_at as created_at
              from public.route_stops rs
              join public.routes r on r.id = rs.route_id
             where rs.status in ('pending', 'arrived')
               and (p_from is null or rs.created_at >= p_from)
               and (p_to is null or rs.created_at <= p_to)
               and not exists (
                   select 1 from public.deliveries d2 where d2.route_stop_id = rs.id
               )
        ), grupos as (
            select date_trunc(p_bucket, created_at) as periodo,
                   count(*) as total,
                   count(*) filter (where status = 'completed') as completed,
                   count(*) filter (where status = 'pending') as pending,
                   count(*) filter (where status = 'partial') as partial,
                   count(*) filter (where status = 'failed') as failed,
                   array_agg(distinct route_id) as route_ids
              from eventos
             group by 1
        ), recorridos as (
            select g.periodo,
                   coalesce(sum(rt.total_km), 0) as distance_km,
                   coalesce(sum(
                       case when rt.started_at is not null and rt.finished_at is not null
                           then (extract(epoch from (rt.finished_at - rt.started_at)) / 60)::numeric
                           else 0
                       end
                   ), 0) as duration_minutes
              from grupos g
              join public.routes rt on rt.id = any(g.route_ids)
             group by g.periodo
        )
        select jsonb_agg(
                   jsonb_build_object(
                       'period', case when p_bucket = 'month'
                           then to_char(g.periodo, 'YYYY-MM')
                           else to_char(g.periodo, 'YYYY-MM-DD')
                       end,
                       'total', g.total,
                       'completed', g.completed,
                       'pending', g.pending,
                       'partial', g.partial,
                       'failed', g.failed,
                       'distanceKm', round(coalesce(r.distance_km, 0), 2),
                       'durationMinutes', round(coalesce(r.duration_minutes, 0), 2)
                   )
                   order by g.periodo
               )
          from grupos g
          left join recorridos r on r.periodo = g.periodo
    ), '[]'::jsonb));
end;
$$;

revoke all on function public.b5_dashboard_report_periods(text, timestamptz, timestamptz, text)
    from public, anon, authenticated;
grant execute on function public.b5_dashboard_report_periods(text, timestamptz, timestamptz, text)
    to service_role;

-- ---------------------------------------------------------------------------
-- 8. Rendimiento por conductor
-- ---------------------------------------------------------------------------
create or replace function public.b5_dashboard_driver_performance(
    p_uid text,
    p_from timestamptz,
    p_to timestamptz
)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.b5_assert_dashboard_access(p_uid);

    return jsonb_build_object('drivers', coalesce((
        with eventos as (
            select l.driver_id as driver_id,
                   d.status::text as status,
                   r.id as route_id
              from public.deliveries d
              join public.route_stops rs on rs.id = d.route_stop_id
              join public.routes r on r.id = rs.route_id
              join public.loads l on l.id = r.load_id
             where (p_from is null or d.created_at >= p_from)
               and (p_to is null or d.created_at <= p_to)
            union all
            select l.driver_id as driver_id,
                   'pending' as status,
                   r.id as route_id
              from public.route_stops rs
              join public.routes r on r.id = rs.route_id
              join public.loads l on l.id = r.load_id
             where rs.status in ('pending', 'arrived')
               and (p_from is null or rs.created_at >= p_from)
               and (p_to is null or rs.created_at <= p_to)
               and not exists (
                   select 1 from public.deliveries d2 where d2.route_stop_id = rs.id
               )
        ), resumen as (
            select driver_id,
                   count(*) as total,
                   count(*) filter (where status = 'completed') as completed,
                   count(*) filter (where status = 'partial') as partial,
                   count(*) filter (where status = 'failed') as failed,
                   array_agg(distinct route_id) as route_ids
              from eventos
             group by driver_id
        ), incidentes as (
            select i.driver_id,
                   count(*) as high_incidents
              from public.incidents i
             where i.severity::text in ('high', 'critical')
               and (p_from is null or i.created_at >= p_from)
               and (p_to is null or i.created_at <= p_to)
             group by i.driver_id
        ), recorridos as (
            select re.driver_id,
                   coalesce(sum(rt.total_km), 0) as distance_km,
                   coalesce(sum(
                       case when rt.started_at is not null and rt.finished_at is not null
                           then (extract(epoch from (rt.finished_at - rt.started_at)) / 60)::numeric
                           else 0
                       end
                   ), 0) as duration_minutes
              from resumen re
              join public.routes rt on rt.id = any(re.route_ids)
             group by re.driver_id
        )
        select jsonb_agg(
                   jsonb_build_object(
                       'driverId', u.id,
                       'driverName', u.name,
                       'total', re.total,
                       'completed', re.completed,
                       'partial', re.partial,
                       'failed', re.failed,
                       'distanceKm', round(coalesce(r.distance_km, 0), 2),
                       'durationMinutes', round(coalesce(r.duration_minutes, 0), 2),
                       'highIncidents', coalesce(i.high_incidents, 0),
                       'completionRate', round(re.completed::numeric / nullif(re.total, 0), 4)
                   )
                   order by u.name, u.id
               )
          from resumen re
          join public.users u on u.id = re.driver_id
          left join incidentes i on i.driver_id = re.driver_id
          left join recorridos r on r.driver_id = re.driver_id
    ), '[]'::jsonb));
end;
$$;

revoke all on function public.b5_dashboard_driver_performance(text, timestamptz, timestamptz)
    from public, anon, authenticated;
grant execute on function public.b5_dashboard_driver_performance(text, timestamptz, timestamptz)
    to service_role;
