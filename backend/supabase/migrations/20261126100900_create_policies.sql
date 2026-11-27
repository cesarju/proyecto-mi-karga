-- MiKarga - Politicas RLS por rol.
-- admin: acceso total a usuarios, tiendas, productos y vehiculos; lectura del resto.
-- logistics: gestion de pedidos, cargas, rutas y paradas; lectura operativa.
-- driver: solo su carga, ruta, paradas y pedidos; escritura de su recorrido.
-- store: solo sus pedidos y su propia tienda.

-- ---------------------------------------------------------------------------
-- users
-- ---------------------------------------------------------------------------
create policy users_admin_all on public.users
    for all to authenticated
    using (public.current_role() = 'admin')
    with check (public.current_role() = 'admin');

create policy users_self_select on public.users
    for select to authenticated
    using (id = public.current_uid());

create policy users_logistics_select on public.users
    for select to authenticated
    using (public.current_role() = 'logistics');

-- ---------------------------------------------------------------------------
-- stores
-- ---------------------------------------------------------------------------
create policy stores_admin_all on public.stores
    for all to authenticated
    using (public.current_role() = 'admin')
    with check (public.current_role() = 'admin');

create policy stores_logistics_select on public.stores
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy stores_store_select on public.stores
    for select to authenticated
    using (public.current_role() = 'store' and id = public.current_store_id());

create policy stores_driver_select on public.stores
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.route_stops rs
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where rs.store_id = stores.id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- products
-- ---------------------------------------------------------------------------
create policy products_admin_all on public.products
    for all to authenticated
    using (public.current_role() = 'admin')
    with check (public.current_role() = 'admin');

create policy products_logistics_select on public.products
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy products_store_select on public.products
    for select to authenticated
    using (public.current_role() = 'store' and active);

create policy products_driver_select on public.products
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.order_items oi
            join public.orders o on o.id = oi.order_id
            join public.loads l on l.id = o.load_id
            where oi.product_id = products.id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- orders
-- ---------------------------------------------------------------------------
create policy orders_admin_select on public.orders
    for select to authenticated
    using (public.current_role() = 'admin');

create policy orders_logistics_all on public.orders
    for all to authenticated
    using (public.current_role() = 'logistics')
    with check (public.current_role() = 'logistics');

create policy orders_driver_select on public.orders
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and load_id in (
            select l.id from public.loads l where l.driver_id = public.current_uid()
        )
    );

create policy orders_store_select on public.orders
    for select to authenticated
    using (public.current_role() = 'store' and store_id = public.current_store_id());

create policy orders_store_insert on public.orders
    for insert to authenticated
    with check (
        public.current_role() = 'store'
        and store_id = public.current_store_id()
        and status = 'requested'
        and requested_by = public.current_uid()
    );

create policy orders_store_update on public.orders
    for update to authenticated
    using (public.current_role() = 'store' and store_id = public.current_store_id())
    with check (
        public.current_role() = 'store'
        and store_id = public.current_store_id()
        and status in ('requested', 'delivered', 'partial')
    );

-- ---------------------------------------------------------------------------
-- order_items
-- ---------------------------------------------------------------------------
create policy order_items_admin_select on public.order_items
    for select to authenticated
    using (public.current_role() = 'admin');

create policy order_items_logistics_all on public.order_items
    for all to authenticated
    using (public.current_role() = 'logistics')
    with check (public.current_role() = 'logistics');

create policy order_items_driver_select on public.order_items
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.orders o
            join public.loads l on l.id = o.load_id
            where o.id = order_items.order_id
              and l.driver_id = public.current_uid()
        )
    );

create policy order_items_store_select on public.order_items
    for select to authenticated
    using (
        public.current_role() = 'store'
        and exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.store_id = public.current_store_id()
        )
    );

create policy order_items_store_insert on public.order_items
    for insert to authenticated
    with check (
        public.current_role() = 'store'
        and exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.store_id = public.current_store_id()
              and o.status = 'requested'
        )
    );

create policy order_items_store_update on public.order_items
    for update to authenticated
    using (
        public.current_role() = 'store'
        and exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.store_id = public.current_store_id()
              and o.status = 'requested'
        )
    )
    with check (
        public.current_role() = 'store'
        and exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.store_id = public.current_store_id()
              and o.status = 'requested'
        )
    );

create policy order_items_store_delete on public.order_items
    for delete to authenticated
    using (
        public.current_role() = 'store'
        and exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.store_id = public.current_store_id()
              and o.status = 'requested'
        )
    );

-- ---------------------------------------------------------------------------
-- vehicles
-- ---------------------------------------------------------------------------
create policy vehicles_admin_all on public.vehicles
    for all to authenticated
    using (public.current_role() = 'admin')
    with check (public.current_role() = 'admin');

create policy vehicles_logistics_select on public.vehicles
    for select to authenticated
    using (public.current_role() = 'logistics');

-- ---------------------------------------------------------------------------
-- loads
-- ---------------------------------------------------------------------------
create policy loads_admin_select on public.loads
    for select to authenticated
    using (public.current_role() = 'admin');

create policy loads_logistics_all on public.loads
    for all to authenticated
    using (public.current_role() = 'logistics')
    with check (public.current_role() = 'logistics');

create policy loads_driver_select on public.loads
    for select to authenticated
    using (public.current_role() = 'driver' and driver_id = public.current_uid());

-- ---------------------------------------------------------------------------
-- routes
-- ---------------------------------------------------------------------------
create policy routes_admin_select on public.routes
    for select to authenticated
    using (public.current_role() = 'admin');

create policy routes_logistics_all on public.routes
    for all to authenticated
    using (public.current_role() = 'logistics')
    with check (public.current_role() = 'logistics');

create policy routes_driver_select on public.routes
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1 from public.loads l
            where l.id = routes.load_id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- route_stops
-- ---------------------------------------------------------------------------
create policy route_stops_admin_select on public.route_stops
    for select to authenticated
    using (public.current_role() = 'admin');

create policy route_stops_logistics_all on public.route_stops
    for all to authenticated
    using (public.current_role() = 'logistics')
    with check (public.current_role() = 'logistics');

create policy route_stops_driver_select on public.route_stops
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.routes r
            join public.loads l on l.id = r.load_id
            where r.id = route_stops.route_id
              and l.driver_id = public.current_uid()
        )
    );

create policy route_stops_store_select on public.route_stops
    for select to authenticated
    using (public.current_role() = 'store' and store_id = public.current_store_id());

-- ---------------------------------------------------------------------------
-- deliveries
-- ---------------------------------------------------------------------------
create policy deliveries_admin_select on public.deliveries
    for select to authenticated
    using (public.current_role() = 'admin');

create policy deliveries_logistics_select on public.deliveries
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy deliveries_driver_select on public.deliveries
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.route_stops rs
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where rs.id = deliveries.route_stop_id
              and l.driver_id = public.current_uid()
        )
    );

create policy deliveries_driver_insert on public.deliveries
    for insert to authenticated
    with check (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.route_stops rs
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where rs.id = deliveries.route_stop_id
              and l.driver_id = public.current_uid()
        )
    );

create policy deliveries_driver_update on public.deliveries
    for update to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.route_stops rs
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where rs.id = deliveries.route_stop_id
              and l.driver_id = public.current_uid()
        )
    )
    with check (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.route_stops rs
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where rs.id = deliveries.route_stop_id
              and l.driver_id = public.current_uid()
        )
    );

create policy deliveries_store_select on public.deliveries
    for select to authenticated
    using (
        public.current_role() = 'store'
        and exists (
            select 1 from public.route_stops rs
            where rs.id = deliveries.route_stop_id
              and rs.store_id = public.current_store_id()
        )
    );

-- ---------------------------------------------------------------------------
-- delivery_items
-- ---------------------------------------------------------------------------
create policy delivery_items_admin_select on public.delivery_items
    for select to authenticated
    using (public.current_role() = 'admin');

create policy delivery_items_logistics_select on public.delivery_items
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy delivery_items_driver_select on public.delivery_items
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id = delivery_items.delivery_id
              and l.driver_id = public.current_uid()
        )
    );

create policy delivery_items_driver_insert on public.delivery_items
    for insert to authenticated
    with check (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id = delivery_items.delivery_id
              and l.driver_id = public.current_uid()
        )
    );

create policy delivery_items_driver_update on public.delivery_items
    for update to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id = delivery_items.delivery_id
              and l.driver_id = public.current_uid()
        )
    )
    with check (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            join public.routes r on r.id = rs.route_id
            join public.loads l on l.id = r.load_id
            where d.id = delivery_items.delivery_id
              and l.driver_id = public.current_uid()
        )
    );

create policy delivery_items_store_select on public.delivery_items
    for select to authenticated
    using (
        public.current_role() = 'store'
        and exists (
            select 1
            from public.deliveries d
            join public.route_stops rs on rs.id = d.route_stop_id
            where d.id = delivery_items.delivery_id
              and rs.store_id = public.current_store_id()
        )
    );

-- ---------------------------------------------------------------------------
-- incidents
-- ---------------------------------------------------------------------------
create policy incidents_admin_select on public.incidents
    for select to authenticated
    using (public.current_role() = 'admin');

create policy incidents_logistics_select on public.incidents
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy incidents_driver_select on public.incidents
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and driver_id = public.current_uid()
        and exists (
            select 1
            from public.routes r
            join public.loads l on l.id = r.load_id
            where r.id = incidents.route_id
              and l.driver_id = public.current_uid()
        )
    );

create policy incidents_driver_insert on public.incidents
    for insert to authenticated
    with check (
        public.current_role() = 'driver'
        and driver_id = public.current_uid()
        and exists (
            select 1
            from public.routes r
            join public.loads l on l.id = r.load_id
            where r.id = incidents.route_id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- vehicle_positions
-- ---------------------------------------------------------------------------
create policy vehicle_positions_admin_select on public.vehicle_positions
    for select to authenticated
    using (public.current_role() = 'admin');

create policy vehicle_positions_logistics_select on public.vehicle_positions
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy vehicle_positions_driver_select on public.vehicle_positions
    for select to authenticated
    using (public.current_role() = 'driver' and driver_id = public.current_uid());

create policy vehicle_positions_driver_insert on public.vehicle_positions
    for insert to authenticated
    with check (
        public.current_role() = 'driver'
        and driver_id = public.current_uid()
        and exists (
            select 1
            from public.routes r
            join public.loads l on l.id = r.load_id
            where r.id = vehicle_positions.route_id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- route_updates
-- ---------------------------------------------------------------------------
create policy route_updates_admin_select on public.route_updates
    for select to authenticated
    using (public.current_role() = 'admin');

create policy route_updates_logistics_select on public.route_updates
    for select to authenticated
    using (public.current_role() = 'logistics');

create policy route_updates_logistics_insert on public.route_updates
    for insert to authenticated
    with check (public.current_role() = 'logistics');

create policy route_updates_driver_select on public.route_updates
    for select to authenticated
    using (
        public.current_role() = 'driver'
        and exists (
            select 1
            from public.routes r
            join public.loads l on l.id = r.load_id
            where r.id = route_updates.route_id
              and l.driver_id = public.current_uid()
        )
    );

-- ---------------------------------------------------------------------------
-- device_tokens
-- ---------------------------------------------------------------------------
create policy device_tokens_admin_select on public.device_tokens
    for select to authenticated
    using (public.current_role() = 'admin');

create policy device_tokens_self_all on public.device_tokens
    for all to authenticated
    using (user_id = public.current_uid())
    with check (user_id = public.current_uid());

-- ---------------------------------------------------------------------------
-- audit_log
-- ---------------------------------------------------------------------------
create policy audit_log_admin_select on public.audit_log
    for select to authenticated
    using (public.current_role() = 'admin');
