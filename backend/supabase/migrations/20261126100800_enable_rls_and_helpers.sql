-- MiKarga - Funciones auxiliares de seguridad y activacion de RLS.
-- El uid proviene del claim "sub" del JWT de Firebase/Supabase.

create or replace function public.current_uid()
returns text
language sql
stable
as $$
    select nullif(auth.jwt() ->> 'sub', '');
$$;

create or replace function public.current_role()
returns public.user_role
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select u.role
    from public.users u
    where u.id = public.current_uid()
      and u.active
    limit 1;
$$;

create or replace function public.current_store_id()
returns uuid
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select u.store_id
    from public.users u
    where u.id = public.current_uid()
      and u.active
    limit 1;
$$;

revoke all on function public.current_uid() from public;
revoke all on function public.current_role() from public;
revoke all on function public.current_store_id() from public;

grant execute on function public.current_uid() to authenticated;
grant execute on function public.current_role() to authenticated;
grant execute on function public.current_store_id() to authenticated;

-- RLS en todas las tablas del dominio.
alter table public.users enable row level security;
alter table public.stores enable row level security;
alter table public.products enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;
alter table public.vehicles enable row level security;
alter table public.loads enable row level security;
alter table public.routes enable row level security;
alter table public.route_stops enable row level security;
alter table public.deliveries enable row level security;
alter table public.delivery_items enable row level security;
alter table public.incidents enable row level security;
alter table public.vehicle_positions enable row level security;
alter table public.route_updates enable row level security;
alter table public.device_tokens enable row level security;
alter table public.audit_log enable row level security;
