// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { HaversineDistanceMatrix } from "../_shared/distance-matrix.ts";
import { createRoutesHandler } from "../routes/handler.ts";
import type { RouteData, RoutesDeps } from "../routes/handler.ts";
import type { PlannedStop } from "../_shared/route-planner.ts";

const ROUTE_ID = "70000000-0000-4000-8000-000000000031";
const UID = "uid_driver_001";
const PLANTA = { lat: -16.4897, lng: -68.1193 };
const PUNTO_VIAL = { lat: -16.495, lng: -68.122 };

const RUTA: RouteData = {
    id: ROUTE_ID,
    version: 3,
    status: "in_progress",
    plant: PLANTA,
    stops: [
        {
            id: "stop-1",
            establishmentId: "tienda-1",
            coordinate: { lat: -16.5085, lng: -68.129 },
            status: "delivered",
            seq: 1,
        },
        {
            id: "stop-2",
            establishmentId: "tienda-2",
            coordinate: { lat: -16.499, lng: -68.117 },
            status: "pending",
            seq: 2,
        },
        {
            id: "stop-3",
            establishmentId: "tienda-3",
            coordinate: { lat: -16.503, lng: -68.143 },
            status: "pending",
            seq: 3,
        },
    ],
};

function post(path: string, body: unknown): Request {
    return new Request(`https://mikarga.test/functions/v1/routes/${path}`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer token" },
        body: JSON.stringify(body),
    });
}

function get(path: string): Request {
    return new Request(`https://mikarga.test/functions/v1/routes/${path}`, {
        headers: { Authorization: "Bearer token" },
    });
}

function crearDeps(
    role: "driver" | "logistics" = "driver",
    guardados: Array<
        { version: number; stops: readonly PlannedStop[]; reason: string; calcMs: number }
    > = [],
): RoutesDeps {
    return {
        verifyToken: async (token) => (token === "token" ? { uid: UID, email: null } : null),
        lookupAccount: async () => ({ role, active: true }),
        matrix: new HaversineDistanceMatrix(25),
        geometry: {
            compute: async () => ({
                points: [PLANTA, PUNTO_VIAL, RUTA.stops[0]!.coordinate],
                encodedPolyline: "polilinea-vial",
                distanceMeters: 2500,
                durationSeconds: 420,
            }),
        },
        getRoute: async () => RUTA,
        isRouteOwner: async () => true,
        saveRecalculation: async (routeId, version, stops, _totalKm, reason, calcMs) => {
            assertEquals(routeId, ROUTE_ID);
            guardados.push({ version, stops, reason, calcMs });
        },
        now: () => 1_800_000_000_000,
    };
}

Deno.test("routes/optimize: ordena, calcula ETA y marca trafico no disponible", async () => {
    const handler = createRoutesHandler(crearDeps("logistics"));
    const response = await handler(
        post(
            "optimize",
            {
                plant: PLANTA,
                stops: [
                    { establishmentId: "t1", lat: -16.5085, lng: -68.129 },
                    { establishmentId: "t2", lat: -16.499, lng: -68.117 },
                ],
            },
        ),
    );
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as {
        order: Array<{ seq: number; eta: string }>;
        totalKm: number;
        trafficUnavailable: boolean;
    };
    assertEquals(cuerpo.order.length, 2);
    assertEquals(cuerpo.order.map((p) => p.seq), [1, 2]);
    assertEquals(cuerpo.totalKm > 0, true);
    assertEquals(cuerpo.trafficUnavailable, true);
});

Deno.test("routes/optimize: una sola parada por establecimiento", async () => {
    const handler = createRoutesHandler(crearDeps("logistics"));
    const response = await handler(
        post("optimize", {
            plant: PLANTA,
            stops: [
                { establishmentId: "t1", lat: -16.5085, lng: -68.129 },
                { establishmentId: "t1", lat: -16.5085, lng: -68.129 },
            ],
        }),
    );
    const cuerpo = await response.json() as { order: unknown[] };
    assertEquals(cuerpo.order.length, 1);
});

Deno.test("routes/recalculate: sin cambio relevante no incrementa la version", async () => {
    const guardados: Array<{
        version: number;
        stops: readonly PlannedStop[];
        reason: string;
        calcMs: number;
    }> = [];
    const handler = createRoutesHandler(crearDeps("driver", guardados));
    const response = await handler(
        post("recalculate", { route_id: ROUTE_ID, position: RUTA.stops[1]!.coordinate }),
    );
    const cuerpo = await response.json() as { recalculated: boolean; version: number };
    assertEquals(cuerpo.recalculated, false);
    assertEquals(cuerpo.version, 3);
    assertEquals(guardados.length, 0);
});

Deno.test("routes/recalculate: con dos posiciones desviadas reordena y guarda calc_ms", async () => {
    const guardados: Array<
        { version: number; stops: readonly PlannedStop[]; reason: string; calcMs: number }
    > = [];
    const desviada = { lat: -16.55, lng: -68.12 };
    const handler = createRoutesHandler(crearDeps("driver", guardados));
    const response = await handler(
        post("recalculate", {
            route_id: ROUTE_ID,
            position: desviada,
            positions: [desviada, desviada],
        }),
    );
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as {
        recalculated: boolean;
        version: number;
        reason: string;
        calcMs: number;
    };
    assertEquals(cuerpo.recalculated, true);
    assertEquals(cuerpo.version, 4);
    assertEquals(cuerpo.reason.includes("deviation"), true);
    assertEquals(cuerpo.calcMs >= 0, true);
    assertEquals(guardados.length, 1);
    assertEquals(guardados[0]?.version, 4);
    assertEquals(guardados[0]?.stops[0]?.id, "stop-1");
    assertEquals(guardados[0]?.stops[0]?.status, "delivered");
});

Deno.test("routes/alternatives: devuelve alternativas con traffic_unavailable", async () => {
    const handler = createRoutesHandler(crearDeps("driver"));
    const response = await handler(get(`alternatives?route_id=${ROUTE_ID}`));
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as {
        alternatives: unknown[];
        trafficUnavailable: boolean;
    };
    assertEquals(cuerpo.alternatives.length, 2);
    assertEquals(cuerpo.trafficUnavailable, true);
});

Deno.test("routes/recalculate: acepta external_id de carga del dispositivo", async () => {
    const handler = createRoutesHandler({
        ...crearDeps("driver"),
        getRoute: async (identificador) => identificador === "car-demo-supervision-1" ? RUTA : null,
    });
    const response = await handler(
        post("recalculate", {
            route_id: "car-demo-supervision-1",
            position: RUTA.stops[1]!.coordinate,
        }),
    );
    assertEquals(response.status, 200);
});

Deno.test("routes/recalculate (RN-15): ETA +15 min dispara recalculo interno", async () => {
    const guardados: Array<{
        version: number;
        stops: readonly PlannedStop[];
        reason: string;
        calcMs: number;
    }> = [];
    const deps = crearDeps("driver", guardados);
    deps.internalSecret = "secreto-interno";
    const handler = createRoutesHandler(deps);
    const respuesta = await handler(
        new Request("https://mikarga.test/functions/v1/routes/recalculate", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "x-mikarga-internal": "secreto-interno",
            },
            body: JSON.stringify({
                route_id: ROUTE_ID,
                position: PLANTA,
                eta_shift_minutes: 16,
            }),
        }),
    );
    const datos = await respuesta.json();
    assertEquals(respuesta.status, 200);
    assertEquals(datos.recalculated, true);
    assertEquals(guardados.length, 1);
    assertEquals(guardados[0]?.reason, "eta_shift");
});

Deno.test("routes: un conductor ajeno no puede recalcular", async () => {
    const handler = createRoutesHandler({
        ...crearDeps("driver"),
        isRouteOwner: async () => false,
    });
    const response = await handler(
        post("recalculate", { route_id: ROUTE_ID, position: RUTA.stops[1]!.coordinate }),
    );
    assertEquals(response.status, 403);
});

Deno.test("routes/geometry: devuelve puntos viales al dueno", async () => {
    const deps = crearDeps("driver");
    deps.geometry.source = () => "osrm_demo";
    const handler = createRoutesHandler(deps);
    const response = await handler(get(`geometry?route_id=${ROUTE_ID}`));
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as {
        available: boolean;
        points: Array<{ lat: number; lng: number }>;
        encodedPolyline: string;
        distanceMeters: number;
        fallback: boolean;
        source: string | null;
    };
    assertEquals(cuerpo.available, true);
    assertEquals(cuerpo.fallback, false);
    assertEquals(cuerpo.source, "osrm_demo");
    assertEquals(cuerpo.points.length, 3);
    assertEquals(cuerpo.points[1], PUNTO_VIAL);
    assertEquals(cuerpo.encodedPolyline, "polilinea-vial");
    assertEquals(cuerpo.distanceMeters, 2500);
});

Deno.test("routes/geometry: sin geometria usa planta y paradas e informa el motivo", async () => {
    const handler = createRoutesHandler({
        ...crearDeps("driver"),
        geometry: {
            compute: async () => null,
            diagnostico: () => "google_403: Permission denied on the service.",
        },
    });
    const response = await handler(get(`geometry?route_id=${ROUTE_ID}`));
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as {
        available: boolean;
        fallback: boolean;
        diagnostico: string | null;
        points: Array<{ lat: number; lng: number }>;
    };
    assertEquals(cuerpo.available, false);
    assertEquals(cuerpo.fallback, true);
    assertEquals(cuerpo.diagnostico, "google_403: Permission denied on the service.");
    assertEquals(cuerpo.points.length, RUTA.stops.length + 1);
});

Deno.test("routes/geometry: un conductor ajeno no puede consultar", async () => {
    const handler = createRoutesHandler({
        ...crearDeps("driver"),
        isRouteOwner: async () => false,
    });
    const response = await handler(get(`geometry?route_id=${ROUTE_ID}`));
    assertEquals(response.status, 403);
});
