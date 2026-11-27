-- MiKarga - Bootstrap SOLO para verificar migraciones y pruebas con un
-- PostgreSQL local cuando Docker no esta disponible.
-- NO se aplica en Supabase: la plataforma ya crea roles, auth y storage.
-- Uso: backend/supabase/dev/run_local_checks.ps1

-- Roles equivalentes a Supabase.
do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'anon') then
        execute 'create role anon nologin noinherit';
    end if;
    if not exists (select 1 from pg_roles where rolname = 'authenticated') then
        execute 'create role authenticated nologin noinherit';
    end if;
    if not exists (select 1 from pg_roles where rolname = 'service_role') then
        execute 'create role service_role nologin noinherit bypassrls';
    end if;
end;
$$;

create schema if not exists auth;
create schema if not exists storage;
create schema if not exists extensions;

-- auth.jwt() lee los claims del request, igual que en Supabase.
create or replace function auth.jwt()
returns jsonb
language sql
stable
as $$
    select coalesce(
        nullif(current_setting('request.jwt.claim', true), ''),
        nullif(current_setting('request.jwt.claims', true), ''),
        '{}'
    )::jsonb;
$$;

create or replace function auth.uid()
returns uuid
language sql
stable
as $$
    select nullif(auth.jwt() ->> 'sub', '')::uuid;
$$;

-- Tablas minimas de Storage usadas por las politicas.
create table if not exists storage.buckets (
    id text primary key,
    name text not null,
    owner uuid,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    public boolean not null default false,
    avif_autodetection boolean not null default false,
    file_size_limit bigint,
    allowed_mime_types text[]
);

create table if not exists storage.objects (
    id uuid primary key default gen_random_uuid(),
    bucket_id text references storage.buckets (id),
    name text not null,
    owner uuid,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    last_accessed_at timestamptz not null default now(),
    metadata jsonb
);

alter table storage.objects enable row level security;

create or replace function storage.foldername(name text)
returns text[]
language sql
immutable
as $$
    select coalesce(
        (string_to_array(name, '/'))[1:greatest(array_length(string_to_array(name, '/'), 1) - 1, 0)],
        array[]::text[]
    );
$$;

-- Privilegios equivalentes a los defaults de Supabase.
grant usage on schema public to anon, authenticated, service_role;
grant usage on schema auth to anon, authenticated, service_role;
grant usage on schema storage to anon, authenticated, service_role;

grant execute on function auth.jwt() to anon, authenticated, service_role;
grant execute on function auth.uid() to anon, authenticated, service_role;
grant execute on function storage.foldername(text) to anon, authenticated, service_role;

grant all on all tables in schema storage to anon, authenticated, service_role;

alter default privileges in schema public
    grant all on tables to anon, authenticated, service_role;
alter default privileges in schema public
    grant all on sequences to anon, authenticated, service_role;
alter default privileges in schema public
    grant execute on functions to service_role;
