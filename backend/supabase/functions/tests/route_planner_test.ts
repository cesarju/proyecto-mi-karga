// deno-lint-ignore-file require-await
import { assertAlmostEquals, assertEquals } from "jsr:@std/assert@1";
import { HaversineDistanceMatrix } from "../_shared/distance-matrix.ts";
import type { DistanceCell, DistanceMatrix } from "../_shared/distance-matrix.ts";
import {
    deduplicarPorEstablecimiento,
    planAlternatives,
    planPendingOnly,
    planRoute,
} from "../_shared/route-planner.ts";
import type { PlannerStop } from "../_shared/route-planner.ts";

const MATRIZ: DistanceMatrix = {
    get: async ({ origins, destinations }) =>
        origins.map(() =>
            destinations.map((): DistanceCell => ({
                distanceMeters: 1_000,
                durationSeconds: 120,
                trafficAvailable: true,
            }))
        ),
};

const PARADAS: PlannerStop[] = [
    { id: "p1", establishmentId: "tienda-1", coordinate: { lat: 1, lng: 0 } },
    { id: "p2", establishmentId: "tienda-2", coordinate: { lat: 2, lng: 0 } },
];

Deno.test("route-planner: deduplica una parada por establecimiento", () => {
    const resultado = deduplicarPorEstablecimiento([
        ...PARADAS,
        { id: "p3", establishmentId: "tienda-1", coordinate: { lat: 3, lng: 0 } },
    ]);
    assertEquals(resultado.map((p) => p.id), ["p1", "p2"]);
});

Deno.test("route-planner: con matriz mock calcula orden, ETA acumulado y trafico", async () => {
    const plan = await planRoute({ lat: 0, lng: 0 }, PARADAS, MATRIZ);
    assertEquals(plan.stops.map((p) => p.id), ["p1", "p2"]);
    assertEquals(plan.stops.map((p) => p.seq), [1, 2]);
    assertEquals(plan.stops.map((p) => p.etaSeconds), [120, 240]);
    assertEquals(plan.totalKm, 2);
    assertEquals(plan.totalMinutes, 4);
    assertEquals(plan.trafficAvailable, true);
});

Deno.test("route-planner: con Haversine reporta traffic_unavailable", async () => {
    const plan = await planRoute(
        { lat: -16.4897, lng: -68.1193 },
        [
            { id: "s1", establishmentId: "s1", coordinate: { lat: -16.5085, lng: -68.129 } },
            { id: "s2", establishmentId: "s2", coordinate: { lat: -16.499, lng: -68.117 } },
        ],
        new HaversineDistanceMatrix(25),
    );
    assertEquals(plan.trafficAvailable, false);
    assertEquals(plan.totalKm > 0, true);
    assertEquals(plan.totalMinutes > 0, true);
});

Deno.test("route-planner: el recalculo conserva las entregadas y reordena solo pendientes", async () => {
    const entregada: PlannerStop = {
        ...PARADAS[0]!,
        status: "delivered",
        seq: 1,
        distanceMeters: 500,
        etaSeconds: 30,
    };
    const pendiente: PlannerStop = { ...PARADAS[1]!, seq: 2 };
    const plan = await planPendingOnly(
        { lat: 0, lng: 0 },
        [entregada, pendiente],
        MATRIZ,
    );
    assertEquals(plan.stops[0]?.id, "p1");
    assertEquals(plan.stops[0]?.status, "delivered");
    assertEquals(plan.stops[0]?.seq, 1);
    assertEquals(plan.stops[1]?.id, "p2");
    assertEquals(plan.stops[1]?.seq, 2);
    assertEquals(plan.stops.length, 2);
});

Deno.test("route-planner: alternativas evitan la primera parada optima", async () => {
    const alternativas = await planAlternatives({ lat: 0, lng: 0 }, PARADAS, MATRIZ);
    assertEquals(alternativas.length, 2);
    assertEquals(alternativas[0]?.stops.length, 2);
    assertEquals(alternativas[1]?.stops.length, 1);
    assertEquals(alternativas[1]?.stops[0]?.id, "p2");
});

Deno.test("route-planner: matriz en cache evita recalcular celdas repetidas", async () => {
    const { CachedDistanceMatrix, MemoryDistanceCache } = await import(
        "../_shared/distance-cache.ts"
    );
    let llamadas = 0;
    const matrizConConteo: DistanceMatrix = {
        get: async (peticion) => {
            llamadas += peticion.origins.length;
            return MATRIZ.get(peticion);
        },
    };
    const cacheada = new CachedDistanceMatrix(matrizConConteo, new MemoryDistanceCache());
    const destinos = PARADAS.map((p) => p.coordinate);
    await cacheada.get({ origins: [{ lat: 0, lng: 0 }], destinations: destinos });
    await cacheada.get({ origins: [{ lat: 0, lng: 0 }], destinations: destinos });
    assertEquals(llamadas, 2);
    assertAlmostEquals(
        (await cacheada.get({ origins: [{ lat: 0, lng: 0 }], destinations: [destinos[0]!] }))[0]
            ?.[0]
            ?.distanceMeters ?? 0,
        1_000,
        0.001,
    );
});
