-- MiKarga - Datos simulados para desarrollo y pruebas.
-- Caso de estudio: PIL Andina S.A., La Paz y El Alto, Bolivia.
-- Los uid son simulados (en produccion provienen de Firebase Auth).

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
-- Usuarios: 1 admin, 1 logistica, 3 conductores y 5 usuarios de tienda.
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
     '10000000-0000-4000-8000-000000000003'),
    ('uid_store_004', 'Responsable Satelite', 'tienda_satelite', 'satelite@mikarga.bo', 'store',
     '10000000-0000-4000-8000-000000000004'),
    ('uid_store_005', 'Responsable Rio Seco', 'tienda_rio_seco', 'rioseco@mikarga.bo', 'store',
     '10000000-0000-4000-8000-000000000005')
on conflict (id) do nothing;

-- ---------------------------------------------------------------------------
-- Productos lacteos (peso por unidad de venta).
-- ---------------------------------------------------------------------------
insert into public.products (id, name, category, unit, weight_kg) values
    ('20000000-0000-4000-8000-000000000001', 'Leche Entera 1 L', 'leche', 'litro', 1.030),
    ('20000000-0000-4000-8000-000000000002', 'Leche Descremada 1 L', 'leche', 'litro', 1.030),
    ('20000000-0000-4000-8000-000000000003', 'Yogurt Natural 1 kg', 'yogurt', 'kg', 1.000),
    ('20000000-0000-4000-8000-000000000004', 'Yogurt de Frutilla 500 g', 'yogurt', 'unidad', 0.520),
    ('20000000-0000-4000-8000-000000000005', 'Queso Fresco 500 g', 'queso', 'unidad', 0.550),
    ('20000000-0000-4000-8000-000000000006', 'Queso Andino 1 kg', 'queso', 'kg', 1.050),
    ('20000000-0000-4000-8000-000000000007', 'Mantequilla 250 g', 'mantequilla', 'unidad', 0.260),
    ('20000000-0000-4000-8000-000000000008', 'Crema de Leche 200 ml', 'crema', 'unidad', 0.210)
on conflict (id) do nothing;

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
