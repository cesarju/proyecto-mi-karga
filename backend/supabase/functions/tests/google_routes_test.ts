// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { decodePolyline, GoogleRoutesGeometry } from "../_shared/google-routes.ts";

const POLYLINE = "_p~iF~ps|U_ulLnnqC_mqNvxq`@";

Deno.test("decodePolyline: convierte la polilinea de ejemplo de Google", () => {
    const puntos = decodePolyline(POLYLINE);
    assertEquals(puntos.length, 3);
    assertEquals(puntos[0], { lat: 38.5, lng: -120.2 });
    assertEquals(puntos[1], { lat: 40.7, lng: -120.95 });
    assertEquals(puntos[2], { lat: 43.252, lng: -126.453 });
});

Deno.test("GoogleRoutesGeometry: envia clave y waypoints sin exponerlos en la respuesta", async () => {
    const captura: {
        cabeceras?: Headers;
        cuerpo?: Record<string, unknown>;
    } = {};
    const fetchFalso: typeof fetch = async (_url, iniciativa) => {
        captura.cabeceras = new Headers(iniciativa?.headers);
        captura.cuerpo = JSON.parse(String(iniciativa?.body)) as Record<string, unknown>;
        return new Response(
            JSON.stringify({
                routes: [{
                    polyline: { encodedPolyline: POLYLINE },
                    distanceMeters: 1234,
                    duration: "300s",
                }],
            }),
            { status: 200, headers: { "Content-Type": "application/json" } },
        );
    };
    const proveedor = new GoogleRoutesGeometry("clave-servidor", fetchFalso);
    const resultado = await proveedor.compute(
        { lat: -16.4897, lng: -68.1193 },
        [{ lat: -16.5085, lng: -68.129 }],
    );
    assertEquals(resultado !== null, true);
    assertEquals(resultado?.points.length, 3);
    assertEquals(resultado?.distanceMeters, 1234);
    assertEquals(resultado?.durationSeconds, 300);
    assertEquals(captura.cabeceras?.get("X-Goog-Api-Key"), "clave-servidor");
    assertEquals(
        (captura.cuerpo?.["intermediates"] as unknown[] | undefined)?.length ?? 0,
        0,
    );
});

Deno.test("GoogleRoutesGeometry: guarda el motivo del rechazo sin exponer la clave", async () => {
    const proveedor = new GoogleRoutesGeometry(
        "clave-servidor",
        async () =>
            new Response(
                JSON.stringify({
                    error: { code: 403, message: "Permission denied on the service." },
                }),
                { status: 403, headers: { "Content-Type": "application/json" } },
            ),
    );

    const resultado = await proveedor.compute({ lat: 0, lng: 0 }, [{ lat: 1, lng: 1 }]);

    assertEquals(resultado, null);
    assertEquals(
        proveedor.diagnostico(),
        "google_403: Permission denied on the service.",
    );
    assertEquals(proveedor.diagnostico()?.includes("clave-servidor"), false);
});

Deno.test("GoogleRoutesGeometry: sin clave o sin respuesta util devuelve null", async () => {
    const sinClave = new GoogleRoutesGeometry("", async () => new Response("{}"));
    assertEquals(await sinClave.compute({ lat: 0, lng: 0 }, [{ lat: 1, lng: 1 }]), null);
    const sinRuta = new GoogleRoutesGeometry(
        "clave",
        async () =>
            new Response(JSON.stringify({ routes: [] }), {
                status: 200,
                headers: { "Content-Type": "application/json" },
            }),
    );
    assertEquals(await sinRuta.compute({ lat: 0, lng: 0 }, [{ lat: 1, lng: 1 }]), null);
});
