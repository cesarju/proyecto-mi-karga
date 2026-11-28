-- MiKarga - Datos simulados para desarrollo y pruebas.
-- Caso de estudio: PIL Andina S.A., La Paz y El Alto, Bolivia.
-- Los uid son simulados (en produccion provienen de Firebase Auth).
-- Los datos operativos reproducen el prototipo demo; external_id conserva
-- los identificadores legibles usados por la app (ped-demo-*, car-demo-*).

-- ---------------------------------------------------------------------------
-- Tiendas, supermercados y distribuidores.
-- ---------------------------------------------------------------------------
insert into public.stores (id, name, type, address, lat, lng) values
    ('10000000-0000-4000-8000-000000000001', 'Tienda Sopocachi', 'store',
     'Av. 20 de Octubre, Sopocachi, La Paz', -16.5085, -68.1290),
    ('10000000-0000-4000-8000-000000000002', 'Supermercado Miraflores', 'supermarket',
     'Av. Saavedra, Miraflores, La Paz', -16.4990, -68.1170),
    ('10000000-0000-4000-8000-000000000003', 'Tienda San Pedro', 'store',
     'Calle 6 de Agosto, San Pedro, La Paz', -16.5030, -68.1430),
    ('10000000-0000-4000-8000-000000000004', 'Distribuidora Satelite', 'distributor',
     'Av. Satelite, Ciudad Satelite, El Alto', -16.5220, -68.1700),
    ('10000000-0000-4000-8000-000000000005', 'Supermercado Rio Seco', 'supermarket',
     'Av. Rio Seco, El Alto', -16.5200, -68.2100)
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Usuarios del prototipo: 1 admin, 1 logistica, 3 conductores y 3 tiendas.
-- ---------------------------------------------------------------------------
insert into public.users (id, name, username, email, role, store_id) values
    ('uid_admin_001', 'Administrador MiKarga', 'admin', 'admin@mikarga.bo', 'admin', null),
    ('uid_logistics_001', 'Logistica PIL Andina', 'logistica', 'logistica@mikarga.bo', 'logistics', null),
    ('uid_driver_001', 'Juan Quispe', 'jquispe', 'juan.quispe@mikarga.bo', 'driver', null),
    ('uid_driver_002', 'Maria Choque', 'mchoque', 'maria.choque@mikarga.bo', 'driver', null),
    ('uid_driver_003', 'Carlos Mamani', 'cmamani', 'carlos.mamani@mikarga.bo', 'driver', null),
    ('uid_store_001', 'Responsable Sopocachi', 'tienda_sopocachi', 'sopocachi@mikarga.bo', 'store',
     '10000000-0000-4000-8000-000000000001'),
    ('uid_store_002', 'Responsable Miraflores', 'tienda_miraflores', 'miraflores@mikarga.bo', 'store',
     '10000000-0000-4000-8000-000000000002'),
    ('uid_store_003', 'Responsable San Pedro', 'tienda_san_pedro', 'sanpedro@mikarga.bo', 'store',
     '10000000-0000-4000-8000-000000000003')
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Productos lacteos: peso por unidad de venta y precio del prototipo.
-- ---------------------------------------------------------------------------
insert into public.products (id, name, category, unit, weight_kg, price_bs, active) values
    ('20000000-0000-4000-8000-000000000001', 'Leche Entera 1 L', 'leche', 'litro', 1.030, 8.50, true),
    ('20000000-0000-4000-8000-000000000002', 'Leche Descremada 1 L', 'leche', 'litro', 1.030, 8.20, true),
    ('20000000-0000-4000-8000-000000000003', 'Yogurt Natural 1 kg', 'yogurt', 'kg', 1.000, 12.00, true),
    ('20000000-0000-4000-8000-000000000004', 'Yogurt de Frutilla 500 g', 'yogurt', 'unidad', 0.520, 6.50, true),
    ('20000000-0000-4000-8000-000000000005', 'Queso Fresco 500 g', 'queso', 'unidad', 0.550, 15.00, true),
    ('20000000-0000-4000-8000-000000000006', 'Queso Andino 1 kg', 'queso', 'kg', 1.050, 28.00, true),
    ('20000000-0000-4000-8000-000000000007', 'Mantequilla 250 g', 'mantequilla', 'unidad', 0.260, 9.00, true),
    ('20000000-0000-4000-8000-000000000008', 'Crema de Leche 200 ml', 'crema', 'unidad', 0.210, 4.50, false)
on conflict (id) do update
    set weight_kg = excluded.weight_kg,
        price_bs = excluded.price_bs,
        active = excluded.active;

-- ---------------------------------------------------------------------------
-- Vehiculos con capacidades distintas.
-- ---------------------------------------------------------------------------
insert into public.vehicles (id, plate, model, capacity_kg, features) values
    ('30000000-0000-4000-8000-000000000001', '1234-ABC', 'Mitsubishi Fuso Canter', 1500,
     array['refrigeracion', 'rampa']),
    ('30000000-0000-4000-8000-000000000002', '5678-DEF', 'Isuzu NPR', 2500,
     array['refrigeracion']),
    ('30000000-0000-4000-8000-000000000003', '9012-GHI', 'Hino 300', 3500,
     array['rampa', 'termografo'])
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Cargas activas del prototipo (car-demo-supervision-*).
-- ---------------------------------------------------------------------------
insert into public.loads (id, external_id, vehicle_id, driver_id, status) values
    ('70000000-0000-4000-8000-000000000001', 'car-demo-supervision-1',
     '30000000-0000-4000-8000-000000000001', 'uid_driver_001', 'in_transit'),
    ('70000000-0000-4000-8000-000000000002', 'car-demo-supervision-2',
     '30000000-0000-4000-8000-000000000002', 'uid_driver_002', 'in_transit'),
    ('70000000-0000-4000-8000-000000000003', 'car-demo-supervision-3',
     '30000000-0000-4000-8000-000000000003', 'uid_driver_003', 'in_transit')
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Pedidos del prototipo (ped-demo-001..003).
-- ---------------------------------------------------------------------------
insert into public.orders
    (id, external_id, store_id, load_id, status, requested_by, approved_by, created_at, approved_at) values
    ('70000000-0000-4000-8000-000000000011', 'ped-demo-001',
     '10000000-0000-4000-8000-000000000001', '70000000-0000-4000-8000-000000000001',
     'approved', 'uid_store_001', 'uid_logistics_001',
     to_timestamp(1760000000), to_timestamp(1760000600)),
    ('70000000-0000-4000-8000-000000000012', 'ped-demo-002',
     '10000000-0000-4000-8000-000000000001', null,
     'requested', 'uid_store_001', null, to_timestamp(1760010000), null),
    ('70000000-0000-4000-8000-000000000013', 'ped-demo-003',
     '10000000-0000-4000-8000-000000000002', null,
     'requested', 'uid_store_002', null, to_timestamp(1760020000), null)
on conflict (id) do nothing;

insert into public.order_items (id, order_id, product_id, qty) values
    ('70000000-0000-4000-8000-000000000021', '70000000-0000-4000-8000-000000000011',
     '20000000-0000-4000-8000-000000000001', 40),
    ('70000000-0000-4000-8000-000000000022', '70000000-0000-4000-8000-000000000011',
     '20000000-0000-4000-8000-000000000005', 20),
    ('70000000-0000-4000-8000-000000000023', '70000000-0000-4000-8000-000000000012',
     '20000000-0000-4000-8000-000000000003', 30),
    ('70000000-0000-4000-8000-000000000024', '70000000-0000-4000-8000-000000000013',
     '20000000-0000-4000-8000-000000000002', 25)
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Rutas de supervision del prototipo.
-- ---------------------------------------------------------------------------
insert into public.routes (id, external_id, load_id, status, version, total_km, started_at) values
    ('70000000-0000-4000-8000-000000000031', 'rut-demo-supervision-1',
     '70000000-0000-4000-8000-000000000001', 'in_progress', 1, 4.335, to_timestamp(1760000600)),
    ('70000000-0000-4000-8000-000000000032', 'rut-demo-supervision-2',
     '70000000-0000-4000-8000-000000000002', 'in_progress', 1, 10.769, to_timestamp(1760000600)),
    ('70000000-0000-4000-8000-000000000033', 'rut-demo-supervision-3',
     '70000000-0000-4000-8000-000000000003', 'in_progress', 1, 11.223, to_timestamp(1760000600))
on conflict (id) do nothing;

insert into public.route_stops (id, route_id, store_id, seq, eta, status) values
    ('70000000-0000-4000-8000-000000000041', '70000000-0000-4000-8000-000000000031',
     '10000000-0000-4000-8000-000000000002', 1, to_timestamp(1760000600) + interval '3 minutes', 'arrived'),
    ('70000000-0000-4000-8000-000000000042', '70000000-0000-4000-8000-000000000031',
     '10000000-0000-4000-8000-000000000001', 2, to_timestamp(1760000600) + interval '7 minutes', 'pending'),
    ('70000000-0000-4000-8000-000000000043', '70000000-0000-4000-8000-000000000031',
     '10000000-0000-4000-8000-000000000003', 3, to_timestamp(1760000600) + interval '11 minutes', 'pending'),
    ('70000000-0000-4000-8000-000000000044', '70000000-0000-4000-8000-000000000032',
     '10000000-0000-4000-8000-000000000003', 1, to_timestamp(1760000600) + interval '8 minutes', 'arrived'),
    ('70000000-0000-4000-8000-000000000045', '70000000-0000-4000-8000-000000000032',
     '10000000-0000-4000-8000-000000000004', 2, to_timestamp(1760000600) + interval '16 minutes', 'pending'),
    ('70000000-0000-4000-8000-000000000046', '70000000-0000-4000-8000-000000000032',
     '10000000-0000-4000-8000-000000000005', 3, to_timestamp(1760000600) + interval '26 minutes', 'pending'),
    ('70000000-0000-4000-8000-000000000047', '70000000-0000-4000-8000-000000000033',
     '10000000-0000-4000-8000-000000000001', 1, to_timestamp(1760000600) + interval '6 minutes', 'arrived'),
    ('70000000-0000-4000-8000-000000000048', '70000000-0000-4000-8000-000000000033',
     '10000000-0000-4000-8000-000000000004', 2, to_timestamp(1760000600) + interval '17 minutes', 'pending'),
    ('70000000-0000-4000-8000-000000000049', '70000000-0000-4000-8000-000000000033',
     '10000000-0000-4000-8000-000000000005', 3, to_timestamp(1760000600) + interval '27 minutes', 'pending')
on conflict (id) do nothing;

-- El resto de entidades (entregas, incidencias, posiciones, tokens y auditoria)
-- se generan en tiempo de ejecucion, igual que en el prototipo demo.
