# Load tests - MiKarga

Carpeta reservada para las pruebas de carga del backend.

## Estado

Vacia en la fase 1.

## Plan previsto

- Herramienta: k6.
- Escenarios:
  - login y consulta de pedidos,
  - optimizacion de ruta (objetivo p95 <= 5 s),
  - sincronizacion masiva de posiciones GPS (cada 30 s por conductor).
- Umbrales iniciales: p95 < 5 s, tasa de error < 1 %.
- Resultados en `load-tests/results/` (ignorados por Git).

No implementar hasta la fase de pruebas de carga.
