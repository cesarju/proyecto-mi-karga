// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { OsrmGeometry } from "../_shared/osrm-routes.ts";

const ORIGEN = { lat: -16.4897, lng: -68.1193 };
const DESTINO = { lat: -16.5085, lng: -68.129 };

Deno.test("OsrmGeometry: convierte GeoJSON a puntos por calles", async () => {
    let urlLlamada = "";
    const fetchFalso: typeof fetch = async (entrada) => {
        urlLlamada = String(entrada);
        return new Response(
            JSON.stringify({
                code: "Ok",
                routes: [{
                    geometry: {
                        coordinates: [
                            [-68.1193, -16.4897],
                            [-68.1225, -16.498],
                            [-68.129, -16.5085],
                        ],
                    },
                    distance: 4087.2,
                    duration: 356.7,
                }],
            }),
            { status: 200, headers: { "Content-Type": "application/json" } },
        );
    };

    const proveedor = new OsrmGeometry(fetchFalso);
    const resultado = await proveedor.compute(ORIGEN, [DESTINO]);

    assertEquals(resultado?.points.length, 3);
    assertEquals(resultado?.points[0], ORIGEN);
    assertEquals(resultado?.points[2], DESTINO);
    assertEquals(resultado?.distanceMeters, 4087.2);
    assertEquals(resultado?.durationSeconds, 356.7);
    assertEquals(resultado?.encodedPolyline, "");
    assertEquals(urlLlamada.includes("overview=full"), true);
    assertEquals(urlLlamada.includes("geometries=geojson"), true);
});

Deno.test("OsrmGeometry: guarda diagnostico cuando OSRM no devuelve ruta", async () => {
    const proveedor = new OsrmGeometry(
        async () =>
            new Response(JSON.stringify({ code: "NoRoute", routes: [] }), {
                status: 200,
                headers: { "Content-Type": "application/json" },
            }),
    );

    const resultado = await proveedor.compute(ORIGEN, [DESTINO]);

    assertEquals(resultado, null);
    assertEquals(proveedor.diagnostico(), "osrm_code_NoRoute");
    assertEquals(proveedor.source(), "osrm_demo");
});
