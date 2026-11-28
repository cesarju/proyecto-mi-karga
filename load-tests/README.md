# Load tests - MiKarga

Pruebas de carga del backend con k6.

## FASE B3

`b3_positions_routes.js` simula **200 vehiculos** enviando posiciones cada 30 s
y disparando recalculos de ruta. Umbrales: p95 < 5 s y tasa de error < 1 %.

```bash
k6 run -e BASE_URL=https://<project>.supabase.co/functions/v1 \
  -e TOKEN=<firebase-id-token> -e ANON_KEY=<anon-key> \
  -e ROUTE_ID=<ruta-activa> -e DURATION=2m load-tests/b3_positions_routes.js
```

Los resultados se guardan en `load-tests/results/` (ignorado por Git). k6 no esta
incluido en el repositorio; instalarlo localmente para ejecutar la prueba.

## Escenarios previstos para fases futuras

- login y consulta de pedidos,
- optimizacion de ruta (objetivo p95 <= 5 s),
- sincronizacion masiva de posiciones GPS (cada 30 s por conductor).
