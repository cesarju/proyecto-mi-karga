-- MiKarga FASE B3: idempotencia de posiciones, cache de matriz y recalculo atomico.
-- client_id ya es unico en vehicle_positions; no se edita la migracion aplicada.

create table if not exists public.distance_matrix_cache (
    id uuid primary key default gen_random_uuid(),
    origin_lat double precision not null,
    origin_lng double precision not null,
    destination_lat double precision not null,
    destination_lng double precision not null,
    provider text not null check (provider in ('google', 'haversine')),
    distance_m double precision not null check (distance_m >= 0),
    duration_s double precision not null check (duration_s >= 0),
    created_at timestamptz not null default now(),
    unique (origin_lat, origin_lng, destination_lat, destination_lng)
);

comment on table public.distance_matrix_cache is
    'Cache de distancias entre establecimientos; solo service role (Edge Functions).';

create index if not exists distance_matrix_cache_created_idx
    on public.distance_matrix_cache (created_at);

alter table public.distance_matrix_cache enable row level security;

-- Sin politicas para anon/authenticated: service role bypassea RLS.

/**
 * Aplica un recalculo de forma atomica: valida la version esperada, reordena
 * las paradas, incrementa version y registra calc_ms en route_updates.
 * Solo se expone a service_role; la Edge Function valida JWT y propiedad.
 */
create or replace function public.b3_apply_recalculation(
    p_route_id uuid,
    p_expected_version integer,
    p_total_km numeric,
    p_stops jsonb,
    p_reason text,
    p_calc_ms integer
)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_version integer;
    v_elemento jsonb;
    v_secuencia integer;
begin
    select version into v_version from public.routes where id = p_route_id for update;
    if v_version is null then
        raise exception 'route_not_found' using errcode = 'P0002';
    end if;
    if v_version <> p_expected_version then
        raise exception 'version_conflict' using errcode = '40001';
    end if;

    -- Desplaza temporalmente todas las secuencias para evitar conflictos
    -- transitorios con la restriccion unica (route_id, seq).
    update public.route_stops
       set seq = seq + 100000
     where route_id = p_route_id;

    for v_elemento in select value from jsonb_array_elements(p_stops) as t(value) loop
        v_secuencia := (v_elemento ->> 'seq')::integer;
        if v_secuencia is null or v_secuencia <= 0 or v_secuencia > 100000 then
            raise exception 'invalid_sequence' using errcode = '22023';
        end if;
        update public.route_stops
           set seq = v_secuencia,
               eta = case
                   when v_elemento ->> 'eta' is null then eta
                   else (v_elemento ->> 'eta')::timestamptz
               end
         where id = (v_elemento ->> 'id')::uuid
           and route_id = p_route_id;
    end loop;

    update public.routes
       set version = v_version + 1,
           total_km = p_total_km
     where id = p_route_id;

    insert into public.route_updates (route_id, reason, new_version, calc_ms)
    values (p_route_id, p_reason, v_version + 1, p_calc_ms);

    return v_version + 1;
end;
$$;

revoke all on function public.b3_apply_recalculation(uuid, integer, numeric, jsonb, text, integer) from public, anon, authenticated;
grant execute on function public.b3_apply_recalculation(uuid, integer, numeric, jsonb, text, integer) to service_role;
