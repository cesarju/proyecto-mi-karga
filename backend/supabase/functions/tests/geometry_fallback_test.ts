// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { FallbackGeometry } from "../_shared/geometry-fallback.ts";
import type { GeometryProvider } from "../_shared/google-routes.ts";

const ORIGEN = { lat: -16.4897, lng: -68.1193 };
const DESTINO = { lat: -16.5085, lng: -68.129 };

Deno.test("FallbackGeometry: usa el segundo proveedor cuando el primero falla", async () => {
    const google: GeometryProvider = {
        compute: async () => null,
        diagnostico: () => "google_403: The caller does not have permission",
        source: () => "google_routes_v2",
    };
    const osrm: GeometryProvider = {
        compute: async () => ({
            points: [ORIGEN, { lat: -16.498, lng: -68.1225 }, DESTINO],
            encodedPolyline: "",
            distanceMeters: 4087,
            durationSeconds: 357,
        }),
        diagnostico: () => null,
        source: () => "osrm_demo",
    };

    const proveedor = new FallbackGeometry([google, osrm]);
    const resultado = await proveedor.compute(ORIGEN, [DESTINO]);

    assertEquals(resultado?.points.length, 3);
    assertEquals(proveedor.source(), "osrm_demo");
    assertEquals(proveedor.diagnostico(), null);
});

Deno.test("FallbackGeometry: conserva los motivos cuando todos fallan", async () => {
    const google: GeometryProvider = {
        compute: async () => null,
        diagnostico: () => "google_403",
    };
    const osrm: GeometryProvider = {
        compute: async () => null,
        diagnostico: () => "osrm_code_NoRoute",
    };

    const proveedor = new FallbackGeometry([google, osrm]);
    const resultado = await proveedor.compute(ORIGEN, [DESTINO]);

    assertEquals(resultado, null);
    assertEquals(proveedor.diagnostico(), "google_403 | osrm_code_NoRoute");
    assertEquals(proveedor.source(), "desconocida");
});
