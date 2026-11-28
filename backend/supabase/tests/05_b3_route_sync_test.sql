-- MiKarga - Pruebas B3 de sincronizacion: idempotencia, cache y recalculo atomico.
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

-- client_id globalmente unico: un reintento del mismo lote no duplica la posicion.
insert into public.vehicle_positions (route_id, driver_id, lat, lng, recorded_at, client_id)
values ('70000000-0000-4000-8000-000000000031', 'uid_driver_001', -16.5, -68.12,
        now(), '55000000-0000-4000-8000-000000000001');

select public.assert_true(
    (select count(*) from public.vehicle_positions
      where client_id = '55000000-0000-4000-8000-000000000001') = 1,
    'la posicion se guarda con su client_id'
);

select public.assert_throws(
    $sql$
        insert into public.vehicle_positions (route_id, driver_id, lat, lng, recorded_at, client_id)
        values ('70000000-0000-4000-8000-000000000031', 'uid_driver_001', -16.5, -68.12,
                now(), '55000000-0000-4000-8000-000000000001')
    $sql$,
    '23505',
    'el mismo client_id no inserta una segunda posicion'
);

-- La cache de distancias solo es accesible por service role.
set local request.jwt.claims = '{"sub":"uid_driver_001","role":"authenticated"}';
set local role authenticated;

select public.assert_true(
    (select count(*) from public.distance_matrix_cache) = 0,
    'un conductor no ve filas de la cache de distancias (RLS sin politicas)'
);

select public.assert_throws(
    $sql$
        insert into public.distance_matrix_cache
            (origin_lat, origin_lng, destination_lat, destination_lng, provider, distance_m, duration_s)
        values (-16.4897, -68.1193, -16.5085, -68.1290, 'haversine', 2200, 317)
    $sql$,
    '42501',
    'un conductor no escribe la cache de distancias'
);

reset role;

insert into public.distance_matrix_cache
    (origin_lat, origin_lng, destination_lat, destination_lng, provider, distance_m, duration_s)
values (-16.4897, -68.1193, -16.5085, -68.1290, 'haversine', 2200, 317);

select public.assert_true(
    (select count(*) from public.distance_matrix_cache) = 1,
    'service role guarda celdas de la matriz en cache'
);

-- Recalculo atomico: solo se reordenan las pendientes, version + 1 y calc_ms.
select public.b3_apply_recalculation(
    '70000000-0000-4000-8000-000000000031',
    1,
    5.25,
    jsonb '[
        {"id":"70000000-0000-4000-8000-000000000041","seq":1,"eta":"2026-11-28T10:03:00Z"},
        {"id":"70000000-0000-4000-8000-000000000042","seq":3,"eta":"2026-11-28T10:12:00Z"},
        {"id":"70000000-0000-4000-8000-000000000043","seq":2,"eta":"2026-11-28T10:09:00Z"}
    ]',
    'deviation,load_change',
    1234
);

select public.assert_true(
    (select version from public.routes where id = '70000000-0000-4000-8000-000000000031') = 2,
    'el recalculo incrementa la version de la ruta'
);

select public.assert_true(
    (select status from public.route_stops
      where id = '70000000-0000-4000-8000-000000000041') = 'arrived',
    'la parada ya visitada conserva su estado'
);

select public.assert_true(
    (select seq from public.route_stops
      where id = '70000000-0000-4000-8000-000000000041') = 1,
    'la parada ya visitada conserva su orden'
);

select public.assert_true(
    (select seq from public.route_stops
      where id = '70000000-0000-4000-8000-000000000043') = 2,
    'las paradas pendientes se reordenan'
);

select public.assert_true(
    (select calc_ms from public.route_updates
      where route_id = '70000000-0000-4000-8000-000000000031'
        and new_version = 2) = 1234,
    'route_updates registra calc_ms y la nueva version'
);

select public.assert_throws(
    $sql$
        select public.b3_apply_recalculation(
            '70000000-0000-4000-8000-000000000031',
            1,
            5.25,
            jsonb '[]',
            'deviation',
            10
        )
    $sql$,
    '40001',
    'una version obsoleta no sobrescribe el recalculo reciente'
);

rollback;
