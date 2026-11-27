-- MiKarga - Indices requeridos y de apoyo para consultas frecuentes.

-- Requeridos por el enunciado.
create index vehicle_positions_route_recorded_idx
    on public.vehicle_positions (route_id, recorded_at desc);

create index routes_load_status_idx
    on public.routes (load_id, status);

create index orders_store_status_idx
    on public.orders (store_id, status);

create index loads_driver_status_idx
    on public.loads (driver_id, status);

-- Apoyo para llaves foraneas y consultas operativas.
create index orders_load_id_idx on public.orders (load_id);
create index order_items_order_id_idx on public.order_items (order_id);
create index order_items_product_id_idx on public.order_items (product_id);
create index loads_vehicle_id_idx on public.loads (vehicle_id);
create index route_stops_route_id_idx on public.route_stops (route_id);
create index route_stops_store_id_idx on public.route_stops (store_id);
create index deliveries_route_stop_id_idx on public.deliveries (route_stop_id);
create index delivery_items_delivery_id_idx on public.delivery_items (delivery_id);
create index delivery_items_order_item_id_idx on public.delivery_items (order_item_id);
create index incidents_route_id_idx on public.incidents (route_id);
create index incidents_driver_id_idx on public.incidents (driver_id);
create index route_updates_route_id_idx on public.route_updates (route_id);
create index device_tokens_user_id_idx on public.device_tokens (user_id);
