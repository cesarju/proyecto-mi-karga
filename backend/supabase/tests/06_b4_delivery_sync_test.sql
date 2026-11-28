-- MiKarga - Pruebas B4: idempotencia, cierre automatico, RLS y notificaciones.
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
-- Entrega parcial idempotente y estado derivado del pedido
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"service_role","role":"service_role"}';

select public.b4_apply_delivery(
    'uid_driver_001',
    'b4000000-0000-4000-8000-000000000001',
    '70000000-0000-4000-8000-000000000042',
    'partial',
    jsonb_build_array(jsonb_build_object(
        'order_item_id', '70000000-0000-4000-8000-000000000021',
        'qty_delivered', 35,
        'qty_pending', 5
    )),
    'Recepcion tienda',
    'uid_driver_001/ent-001/foto.jpg',
    null
);

select public.assert_true(
    (select status from public.orders where id = '70000000-0000-4000-8000-000000000011') = 'partial',
    'la entrega parcial marca el pedido como partial'
);

select public.assert_true(
    (select status from public.route_stops where id = '70000000-0000-4000-8000-000000000042') = 'completed',
    'la parada queda completada al registrar la entrega'
);

select public.assert_true(
    (select evidence_path from public.deliveries
      where client_id = 'b4000000-0000-4000-8000-000000000001') =
        'uid_driver_001/ent-001/foto.jpg',
    'la ruta privada de evidencia se persiste con la entrega'
);

select public.b4_apply_delivery(
    'uid_driver_001',
    'b4000000-0000-4000-8000-000000000001',
    '70000000-0000-4000-8000-000000000042',
    'partial',
    '[]'::jsonb
);

select public.assert_true(
    (select count(*) from public.deliveries
      where client_id = 'b4000000-0000-4000-8000-000000000001') = 1,
    'reintentar el mismo client_id no duplica la entrega'
);

select public.assert_true(
    (select count(*) from public.delivery_items
      where delivery_id = (select id from public.deliveries
                           where client_id = 'b4000000-0000-4000-8000-000000000001')) = 1,
    'reintentar la entrega no duplica sus items'
);

-- ---------------------------------------------------------------------------
-- Confirmacion de recepcion: solo la tienda duena del pedido
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_store_001","role":"authenticated"}';
set local role authenticated;

select public.b4_store_confirm('ped-demo-001', 'Ana Perez');

select public.assert_true(
    (select status from public.orders where external_id = 'ped-demo-001') = 'received',
    'la tienda duena confirma la recepcion de su pedido'
);

select public.assert_throws(
    $sql$ select public.b4_store_confirm('ped-demo-001', 'Otro') $sql$,
    '23514',
    'una tienda no confirma dos veces el mismo pedido'
);

reset role;
set local request.jwt.claims = '{"sub":"uid_store_002","role":"authenticated"}';
set local role authenticated;

select public.assert_throws(
    $sql$ select public.b4_store_confirm('ped-demo-001', 'Otro') $sql$,
    '42501',
    'otra tienda tampoco puede confirmar el pedido'
);

reset role;

-- ---------------------------------------------------------------------------
-- Cierre automatico: todas las paradas resueltas => carga y vehiculo libres
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"service_role","role":"service_role"}';

update public.route_stops
   set status = 'completed'
 where id = '70000000-0000-4000-8000-000000000047';
update public.vehicles
   set status = 'assigned'
 where id = '30000000-0000-4000-8000-000000000003';

select public.b4_apply_delivery(
    'uid_driver_003',
    'b4000000-0000-4000-8000-000000000002',
    '70000000-0000-4000-8000-000000000048',
    'completed', '[]'::jsonb
);

select public.assert_true(
    (select status from public.loads where external_id = 'car-demo-supervision-3') = 'in_transit',
    'la carga sigue en transito mientras quede una parada pendiente'
);

select public.b4_apply_delivery(
    'uid_driver_003',
    'b4000000-0000-4000-8000-000000000003',
    '70000000-0000-4000-8000-000000000049',
    'completed', '[]'::jsonb
);

select public.assert_true(
    (select status from public.loads where external_id = 'car-demo-supervision-3') = 'completed',
    'la carga se cierra automaticamente al resolver todas las paradas'
);

select public.assert_true(
    (select status from public.routes where external_id = 'rut-demo-supervision-3') = 'completed',
    'la ruta se cierra junto con la carga'
);

select public.assert_true(
    (select status from public.vehicles
      where id = '30000000-0000-4000-8000-000000000003') = 'available',
    'el vehiculo queda disponible al cerrar la carga'
);

-- ---------------------------------------------------------------------------
-- Incidencia grave, buzon de notificaciones y cambio critico de ruta
-- ---------------------------------------------------------------------------
select public.assert_true(
    (select count(*) from public.notification_outbox
      where data ->> 'kind' = 'critical_incident') = 0,
    'el buzon empieza sin avisos de incidencias'
);

select public.b4_apply_incident(
    'uid_driver_001',
    'b4000000-0000-4000-8000-000000000004',
    'rut-demo-supervision-1',
    'retraso',
    'high',
    'Retraso por bloqueo de via'
);

select public.assert_true(
    (select count(*) from public.notification_outbox
      where data ->> 'kind' = 'critical_incident'
        and user_id in ('uid_logistics_001', 'uid_admin_001')) = 2,
    'una incidencia grave avisa a logistica y administracion'
);

insert into public.route_updates (route_id, reason, new_version, calc_ms)
values ('70000000-0000-4000-8000-000000000031', 'eta_shift', 2, 1200);

select public.assert_true(
    (select count(*) from public.notification_outbox
      where data ->> 'kind' = 'critical_recalculation'
        and screen = 'SUPERVISION') = 2,
    'un recalculo critico avisa a supervision'
);

select public.assert_true(
    (select count(*) from public.notification_outbox
      where data ->> 'kind' = 'critical_recalculation'
        and user_id = 'uid_driver_001'
        and screen = 'RUTA') = 1,
    'el conductor recibe el aviso de su ruta recalculada'
);

-- ---------------------------------------------------------------------------
-- Supervisión: solo recorridos activos y su próxima parada
-- ---------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"uid_logistics_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    jsonb_typeof(public.b4_active_drivers()) = 'array',
    'supervision devuelve una lista de conductores activos'
);

select public.assert_true(
    (select count(*) from jsonb_array_elements(public.b4_active_drivers()) conductor
      where conductor.value ->> 'driverId' = 'uid_driver_001'
        and conductor.value ? 'eta'
        and conductor.value ? 'nextStopId'
        and conductor.value ->> 'loadId' = 'car-demo-supervision-1') = 1,
    'la supervision incluye carga, proxima parada y ETA del conductor activo'
);

select public.assert_true(
    (select count(*) from jsonb_array_elements(public.b4_active_drivers()) conductor
      where conductor.value ->> 'driverId' = 'uid_driver_003') = 0,
    'la supervision excluye conductores cuya carga ya cerro'
);

set local request.jwt.claims = '{"sub":"uid_driver_001","role":"authenticated"}';
select public.assert_throws(
    $sql$ select public.b4_active_drivers() $sql$,
    '42501',
    'un conductor no puede consultar la supervision global'
);

reset role;

-- ---------------------------------------------------------------------------
-- Tokens FCM: solo el dueno puede registrar y borrar los suyos
-- ---------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"uid_driver_002","role":"authenticated"}';

select public.b4_device_token_upsert('token-b4-driver-002');

select public.assert_true(
    (select count(*) from public.device_tokens
      where user_id = 'uid_driver_002' and fcm_token = 'token-b4-driver-002') = 1,
    'el conductor registra su token FCM'
);

select public.assert_true(
    (select count(*) from public.device_tokens where user_id = 'uid_driver_001') = 0,
    'no se registra un token para otro usuario'
);

select public.b4_device_token_upsert('token-b4-driver-002-nuevo');

select public.assert_true(
    (select count(*) from public.device_tokens
      where user_id = 'uid_driver_002' and fcm_token like 'token-b4-driver-002%') = 1,
    'actualizar el token no deja duplicados'
);

select public.b4_device_token_delete('token-b4-driver-002-nuevo');

select public.assert_true(
    (select count(*) from public.device_tokens where user_id = 'uid_driver_002') = 0,
    'cerrar sesion borra el token del usuario'
);

-- ---------------------------------------------------------------------------
-- RLS de Storage: evidencias solo en la carpeta del conductor autenticado
-- ---------------------------------------------------------------------------
select public.assert_throws(
    $sql$
        insert into storage.objects (bucket_id, name)
        values ('evidences', 'uid_driver_003/ent-004/foto.jpg')
    $sql$,
    '42501',
    'el conductor no sube evidencias a la carpeta de otro conductor'
);

insert into storage.objects (bucket_id, name)
values ('evidences', 'uid_driver_002/ent-004/foto.jpg');

reset role;

select public.assert_true(
    (select count(*) from storage.objects
      where name = 'uid_driver_002/ent-004/foto.jpg') = 1,
    'el conductor sube evidencias a su propia carpeta'
);

rollback;
