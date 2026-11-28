// deno-lint-ignore-file require-await
import { assertAlmostEquals, assertEquals } from "jsr:@std/assert@1";
import { HaversineDistanceMatrix } from "../_shared/distance-matrix.ts";
import type { DistanceCell, DistanceMatrix } from "../_shared/distance-matrix.ts";
import { nearestNeighbor } from "../_shared/nearest-neighbor.ts";

const MATRIZ_FIJA: DistanceMatrix = {
    get: async ({ origins, destinations }) =>
        origins.map(() =>
            destinations.map((): DistanceCell => ({
                distanceMeters: 1_000,
                durationSeconds: 60,
                trafficAvailable: true,
            }))
        ),
};

Deno.test("nearest-neighbor: ordena por distancia usando la matriz inyectada", async () => {
    const matriz: DistanceMatrix = {
        get: async ({ origins, destinations }) =>
            origins.map((_origen) =>
                destinations.map((destino) => ({
                    distanceMeters: destino.lat * 1_000,
                    durationSeconds: destino.lat * 60,
                    trafficAvailable: false,
                }))
            ),
    };
    const resultado = await nearestNeighbor(
        { lat: 0, lng: 0 },
        [
            { id: "lejana", coordinate: { lat: 3, lng: 0 } },
            { id: "cercana", coordinate: { lat: 1, lng: 0 } },
            { id: "media", coordinate: { lat: 2, lng: 0 } },
        ],
        matriz,
    );
    assertEquals(resultado.order.map((p) => p.id), ["cercana", "media", "lejana"]);
    assertEquals(resultado.totalDistanceMeters, 6_000);
    assertEquals(resultado.totalDurationSeconds, 360);
    assertEquals(resultado.trafficAvailable, false);
});

Deno.test("nearest-neighbor: con matriz fija respeta el orden de entrada y acumula tramos", async () => {
    const resultado = await nearestNeighbor(
        { lat: 0, lng: 0 },
        [
            { id: "a", coordinate: { lat: 1, lng: 1 } },
            { id: "b", coordinate: { lat: 2, lng: 2 } },
        ],
        MATRIZ_FIJA,
    );
    assertEquals(resultado.order.map((p) => p.id), ["a", "b"]);
    assertEquals(resultado.legs.length, 2);
    assertEquals(resultado.legs[0]?.fromId, "planta");
    assertEquals(resultado.legs[1]?.fromId, "a");
    assertAlmostEquals(resultado.totalDistanceMeters, 2_000, 0.001);
    assertEquals(resultado.trafficAvailable, true);
});

Deno.test("nearest-neighbor: lista vacia no consulta la matriz", async () => {
    let consultas = 0;
    const matriz: DistanceMatrix = {
        get: async (peticion) => {
            consultas += peticion.origins.length;
            return [];
        },
    };
    const resultado = await nearestNeighbor({ lat: 0, lng: 0 }, [], matriz);
    assertEquals(consultas, 0);
    assertEquals(resultado.order.length, 0);
});

Deno.test("nearest-neighbor: funciona con Haversine real", async () => {
    const resultado = await nearestNeighbor(
        { lat: -16.4897, lng: -68.1193 },
        [
            { id: "sopocachi", coordinate: { lat: -16.5085, lng: -68.129 } },
            { id: "miraflores", coordinate: { lat: -16.499, lng: -68.117 } },
        ],
        new HaversineDistanceMatrix(25),
    );
    assertEquals(resultado.order[0]?.id, "miraflores");
    assertEquals(resultado.trafficAvailable, false);
    assertEquals(resultado.totalDistanceMeters > 0, true);
});
