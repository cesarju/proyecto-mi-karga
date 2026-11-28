-- MiKarga - Pruebas B5: RPCs agregados del dashboard web.
-- Se ejecuta dentro de una transaccion y termina con rollback.

begin;

create or replace function public.assert_true(p_condition boolean, p_message text)
returns void
language plpgsql
as $$
begin
    if p_condition is not true then
        raise exception 'ASSERT FAILED: %', p_message;
    end if;
    raise notice 'PASS: %', p_message;
end;
$$;

create or replace function public.assert_throws(p_sql text, p_sqlstate text, p_message text)
returns void
language plpgsql
as $$
declare
    v_state text;
begin
    begin
        execute p_sql;
    exception when others then
        get stacked diagnostics v_state = returned_sqlstate;
        if v_state <> p_sqlstate then
            raise exception 'ASSERT FAILED: % (expected %, got %)', p_message, p_sqlstate, v_state;
        end if;
        raise notice 'PASS: %', p_message;
        return;
    end;
    raise exception 'ASSERT FAILED: % (no exception raised)', p_message;
end;
$$;

-- ---------------------------------------------------------------------------
-- Fixtures deterministas dento de la transaccion
-- ---------------------------------------------------------------------------
set local role service_role;
set local request.jwt.claims = '{"sub":"service_role","role":"service_role"}';

update public.route_stops
   set created_at = '2026-11-20 10:00:00+00',
       eta = case id
           when '70000000-0000-4000-8000-000000000042' then '2026-11-20 10:06:00+00'::timestamptz
           when '70000000-0000-4000-8000-000000000048' then '2026-11-20 10:09:00+00'::timestamptz
           else eta
       end
 where id in (
     '70000000-0000-4000-8000-000000000041',
     '70000000-0000-4000-8000-000000000042',
     '70000000-0000-4000-8000-000000000043',
     '70000000-0000-4000-8000-000000000044',
     '70000000-0000-4000-8000-000000000045',
     '70000000-0000-4000-8000-000000000046',
     '70000000-0000-4000-8000-000000000047',
     '70000000-0000-4000-8000-000000000048',
     '70000000-0000-4000-8000-000000000049'
 );

update public.routes
   set total_km = 5.00,
       started_at = '2026-11-20 10:00:00+00',
       finished_at = '2026-11-20 10:20:00+00'
 where id = '70000000-0000-4000-8000-000000000031';

update public.routes
   set total_km = 7.00,
       started_at = '2026-11-20 10:00:00+00',
       finished_at = '2026-11-20 10:20:00+00'
 where id = '70000000-0000-4000-8000-000000000033';

insert into public.deliveries
    (id, route_stop_id, status, created_at, evidence_path, signature_path, received_by)
values
    ('a1000000-0000-4000-8000-000000000001',
     '70000000-0000-4000-8000-000000000042', 'completed',
     '2026-11-20 10:05:00+00', 'uid_driver_001/ent-001/foto.jpg',
     'uid_driver_001/ent-001/firma.png', 'Ana Perez'),
    ('a1000000-0000-4000-8000-000000000002',
     '70000000-0000-4000-8000-000000000048', 'partial',
     '2026-11-20 10:10:00+00', null, null, null);

insert into public.delivery_items
    (id, delivery_id, order_item_id, qty_delivered, qty_pending)
values
    ('a2000000-0000-4000-8000-000000000001',
     'a1000000-0000-4000-8000-000000000001',
     '70000000-0000-4000-8000-000000000021', 35, 5);

insert into public.incidents
    (id, route_id, delivery_id, driver_id, type, severity, description, created_at)
values
    ('a3000000-0000-4000-8000-000000000001',
     '70000000-0000-4000-8000-000000000031',
     'a1000000-0000-4000-8000-000000000001',
     'uid_driver_001', 'retraso', 'high', 'Bloqueo de via',
     '2026-11-20 10:06:00+00');

-- ---------------------------------------------------------------------------
-- Autorizacion: admin/logistics permitidos, demas roles y uid inactivo denegados
-- ---------------------------------------------------------------------------
select public.assert_true(
    (public.b5_dashboard_fleet('uid_admin_001') -> 'drivers') is not null,
    'admin consulta la flota del dashboard'
);
select public.assert_true(
    (public.b5_dashboard_fleet('uid_logistics_001') -> 'totals') is not null,
    'logistica consulta la flota del dashboard'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_fleet('uid_driver_001') $sql$,
    '42501', 'un conductor no consulta la flota del dashboard'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_deliveries('uid_store_001') $sql$,
    '42501', 'una tienda no consulta las entregas del dashboard'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_report_summary('uid_driver_002', null, null) $sql$,
    '42501', 'un conductor no consulta resumenes'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_report_periods('uid_store_003', null, null) $sql$,
    '42501', 'una tienda no consulta periodos'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_driver_performance('uid_driver_003', null, null) $sql$,
    '42501', 'un conductor no consulta rendimiento'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_delivery_detail('uid_store_002', null) $sql$,
    '42501', 'una tienda no consulta el detalle'
);

update public.users set active = false where id = 'uid_logistics_001';
select public.assert_throws(
    $sql$ select public.b5_dashboard_fleet('uid_logistics_001') $sql$,
    '42501', 'un perfil inactivo de logistica no consulta la flota'
);
update public.users set active = true where id = 'uid_logistics_001';

select public.assert_true(
    public.b5_dashboard_delivery_detail('uid_admin_001', null) -> 'delivery' = 'null'::jsonb,
    'un id de detalle nulo devuelve delivery null'
);

-- Los RPC solo se exponen a service_role, nunca a PostgREST/authenticated.
set local role authenticated;
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
select public.assert_throws(
    $sql$ select public.b5_dashboard_fleet('uid_logistics_001') $sql$,
    '42501', 'authenticated no puede ejecutar el RPC directamente'
);
reset role;
set local role service_role;
set local request.jwt.claims = '{"sub":"service_role","role":"service_role"}';

-- ---------------------------------------------------------------------------
-- Flota: solo recorridos activos, ultima posicion y proxima parada
-- ---------------------------------------------------------------------------
insert into public.vehicle_positions
    (id, route_id, driver_id, lat, lng, speed, recorded_at, client_id)
values
    ('a4000000-0000-4000-8000-000000000001',
     '70000000-0000-4000-8000-000000000031', 'uid_driver_001',
     -16.5000, -68.1200, 20, '2026-11-20 10:01:00+00',
     'a5000000-0000-4000-8000-000000000001'),
    ('a4000000-0000-4000-8000-000000000002',
     '70000000-0000-4000-8000-000000000031', 'uid_driver_001',
     -16.5100, -68.1300, 32, '2026-11-20 10:02:00+00',
     'a5000000-0000-4000-8000-000000000002');

update public.loads set status = 'completed'
 where id = '70000000-0000-4000-8000-000000000002';
update public.routes set status = 'completed', total_km = 0
 where id = '70000000-0000-4000-8000-000000000032';
update public.vehicles set status = 'assigned'
 where id = '30000000-0000-4000-8000-000000000001';
update public.vehicles set status = 'out_of_service'
 where id = '30000000-0000-4000-8000-000000000003';

select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_fleet('uid_admin_001') -> 'drivers')) = 2,
    'la flota solo incluye cargas in_transit con ruta in_progress'
);
select public.assert_true(
    (select (f ->> 'lat')::numeric
       from jsonb_array_elements(public.b5_dashboard_fleet('uid_logistics_001') -> 'drivers') f
      where f ->> 'driverId' = 'uid_driver_001') = -16.5100,
    'la flota usa la posicion mas reciente de cada ruta'
);
select public.assert_true(
    (select f ->> 'nextStoreName'
       from jsonb_array_elements(public.b5_dashboard_fleet('uid_admin_001') -> 'drivers') f
      where f ->> 'driverId' = 'uid_driver_001') = 'Supermercado Miraflores',
    'la flota incluye la tienda de la siguiente parada pendiente o arrived'
);
select public.assert_true(
    (public.b5_dashboard_fleet('uid_admin_001') -> 'totals' ->> 'active')::int = 1
    and (public.b5_dashboard_fleet('uid_admin_001') -> 'totals' ->> 'available')::int = 1
    and (public.b5_dashboard_fleet('uid_admin_001') -> 'totals' ->> 'outOfService')::int = 1,
    'los totals cuentan los vehiculos por estado'
);

-- ---------------------------------------------------------------------------
-- Entregas: reales, paradas pendientes, filtros y rango
-- ---------------------------------------------------------------------------
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00',
            null, null, null) -> 'deliveries')) = 9,
    'el listado incluye 2 entregas reales y 7 paradas pendientes'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00',
            'partial', null, null) -> 'deliveries')) = 1,
    'el filtro por estado devuelve solo entregas parciales'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00',
            'pending', null, null) -> 'deliveries')) = 7,
    'el filtro pending devuelve paradas sin entrega'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_logistics_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00',
            null, '10000000-0000-4000-8000-000000000001', null) -> 'deliveries')) = 2,
    'el filtro por tienda restringe las entregas'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00',
            null, null, 'uid_driver_003') -> 'deliveries')) = 3,
    'el filtro por conductor restringe las entregas'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_deliveries(
            'uid_admin_001', '2027-01-01 00:00:00+00', '2027-01-02 00:00:00+00',
            null, null, null) -> 'deliveries')) = 0,
    'un rango sin eventos devuelve un array vacio'
);
select public.assert_true(
    public.b5_dashboard_deliveries(
        'uid_admin_001', null, null, 'completed', null, null
    ) -> 'deliveries' -> 0 ->> 'evidencePath' = 'uid_driver_001/ent-001/foto.jpg',
    'el listado expone la ruta privada que la Edge Function firma'
);

-- ---------------------------------------------------------------------------
-- Detalle de entrega real y de parada pendiente
-- ---------------------------------------------------------------------------
select public.assert_true(
    public.b5_dashboard_delivery_detail(
        'uid_admin_001', 'a1000000-0000-4000-8000-000000000001'
    ) -> 'delivery' ->> 'status' = 'completed'
    and public.b5_dashboard_delivery_detail(
        'uid_admin_001', 'a1000000-0000-4000-8000-000000000001'
    ) -> 'delivery' ->> 'storeName' = 'Tienda Sopocachi',
    'el detalle de una entrega real incluye estado y tienda'
);
select public.assert_true(
    public.b5_dashboard_delivery_detail(
        'uid_logistics_001', 'a1000000-0000-4000-8000-000000000001'
    ) -> 'delivery' -> 'items' -> 0 ->> 'qtyDelivered' = '35'
    and public.b5_dashboard_delivery_detail(
        'uid_logistics_001', 'a1000000-0000-4000-8000-000000000001'
    ) -> 'delivery' -> 'incidents' -> 0 ->> 'severity' = 'high',
    'el detalle incluye items e incidencias'
);
select public.assert_true(
    public.b5_dashboard_delivery_detail(
        'uid_admin_001', '70000000-0000-4000-8000-000000000043'
    ) -> 'delivery' ->> 'status' = 'pending'
    and public.b5_dashboard_delivery_detail(
        'uid_admin_001', '70000000-0000-4000-8000-000000000043'
    ) -> 'delivery' -> 'items' = '[]'::jsonb,
    'una parada sin entrega se expone como detalle pending'
);
select public.assert_true(
    public.b5_dashboard_delivery_detail(
        'uid_admin_001', 'b1000000-0000-4000-8000-000000000001'
    ) -> 'delivery' = 'null'::jsonb,
    'un id desconocido devuelve delivery null'
);

-- ---------------------------------------------------------------------------
-- Resumen, periodos y rendimiento
-- ---------------------------------------------------------------------------
select public.assert_true(
    public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'total' = '9'
    and public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'completed' = '1'
    and public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'partial' = '1'
    and public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'pending' = '7',
    'el resumen cuenta todos los estados derivados'
);
select public.assert_true(
    public.b5_dashboard_report_summary(
        'uid_logistics_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'distanceKm' = '12.00'
    and public.b5_dashboard_report_summary(
        'uid_logistics_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'durationMinutes' = '40.00',
    'el resumen suma distancia y duracion de rutas distintas'
);
select public.assert_true(
    public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'onTime' = '1'
    and public.b5_dashboard_report_summary(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
    ) -> 'summary' ->> 'late' = '1',
    'onTime y late se derivan del ETA frente a created_at'
);
select public.assert_true(
    public.b5_dashboard_report_summary(
        'uid_admin_001', '2027-01-01 00:00:00+00', '2027-01-02 00:00:00+00'
    ) -> 'summary' = jsonb_build_object(
        'total', 0, 'completed', 0, 'pending', 0, 'partial', 0, 'failed', 0,
        'distanceKm', 0, 'durationMinutes', 0, 'onTime', 0, 'late', 0
    ),
    'un rango vacio devuelve el resumen en cero'
);
select public.assert_true(
    public.b5_dashboard_report_periods(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'day'
    ) -> 'periods' -> 0 ->> 'period' = '2026-11-20'
    and (select count(*) from jsonb_array_elements(
        public.b5_dashboard_report_periods(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'week'
        ) -> 'periods')) = 1
    and public.b5_dashboard_report_periods(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'week'
    ) -> 'periods' -> 0 ->> 'period' = '2026-11-16'
    and public.b5_dashboard_report_periods(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'month'
    ) -> 'periods' -> 0 ->> 'period' = '2026-11',
    'los periodos day, week y month se agrupan correctamente'
);
select public.assert_true(
    public.b5_dashboard_report_periods(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'day'
    ) -> 'periods' -> 0 ->> 'total' = '9'
    and public.b5_dashboard_report_periods(
        'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00', 'day'
    ) -> 'periods' -> 0 ->> 'distanceKm' = '12.00',
    'cada periodo incluye conteos, distancia y duracion'
);
select public.assert_true(
    public.b5_dashboard_report_periods(
        'uid_admin_001', '2027-01-01 00:00:00+00', '2027-01-02 00:00:00+00', 'day'
    ) -> 'periods' = '[]'::jsonb,
    'un rango sin entregas devuelve periods vacio'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_report_periods(
        'uid_admin_001', null, null, 'trimestre') $sql$,
    '23514', 'un bucket distinto de day/week/month se rechaza'
);
select public.assert_throws(
    $sql$ select public.b5_dashboard_deliveries('uid_admin_001', null, null, 'entregado') $sql$,
    '23514', 'un estado de entrega desconocido se rechaza'
);
select public.assert_true(
    (select count(*) from jsonb_array_elements(
        public.b5_dashboard_driver_performance(
            'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
        ) -> 'drivers')) = 3,
    'el rendimiento agrupa por conductor con eventos en el rango'
);
select public.assert_true(
    (select (d ->> 'highIncidents')::int
       from jsonb_array_elements(
           public.b5_dashboard_driver_performance(
               'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
           ) -> 'drivers'
       ) d
      where d ->> 'driverId' = 'uid_driver_001') = 1
    and (select (d ->> 'completionRate')::numeric
       from jsonb_array_elements(
           public.b5_dashboard_driver_performance(
               'uid_admin_001', '2026-11-20 00:00:00+00', '2026-11-21 00:00:00+00'
           ) -> 'drivers'
       ) d
      where d ->> 'driverId' = 'uid_driver_001') = 0.3333,
    'el rendimiento cuenta incidencias graves y tasa de completion'
);
select public.assert_true(
    (public.b5_dashboard_driver_performance(
        'uid_admin_001', '2027-01-01 00:00:00+00', '2027-01-02 00:00:00+00'
    ) -> 'drivers') = '[]'::jsonb,
    'un rango vacio devuelve drivers vacio'
);

reset role;
rollback;
