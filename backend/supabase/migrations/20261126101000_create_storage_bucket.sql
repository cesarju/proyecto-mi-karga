-- MiKarga - Bucket privado de evidencias y politicas de Storage.
-- Convencion de ruta: <delivery_id>/<archivo>.

insert into storage.buckets (id, name, public)
values ('evidences', 'evidences', false)
on conflict (id) do update set public = false;

-- El conductor sube evidencia solo para sus propias entregas.
create policy evidences_driver_insert on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'evidences'
        and public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id::text = (storage.foldername(name))[1]
              and l.driver_id = public.current_uid()
        )
    );

-- El conductor puede leer su propia evidencia.
create policy evidences_driver_select on storage.objects
    for select to authenticated
    using (
        bucket_id = 'evidences'
        and public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id::text = (storage.foldername(name))[1]
              and l.driver_id = public.current_uid()
        )
    );

-- Logistica y administracion leen todas las evidencias.
create policy evidences_staff_select on storage.objects
    for select to authenticated
    using (
        bucket_id = 'evidences'
        and public.current_role() in ('admin', 'logistics')
    );
