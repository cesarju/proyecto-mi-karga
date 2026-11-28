/** Vecino mas cercano sobre una matriz de distancias inyectada. */

import type { Coordinate } from "./geo.ts";
import type { DistanceMatrix } from "./distance-matrix.ts";

export interface NeighborStop {
    id: string;
    coordinate: Coordinate;
}

export interface NeighborLeg {
    fromId: string;
    toId: string;
    distanceMeters: number;
    durationSeconds: number;
}

export interface NeighborResult {
    order: NeighborStop[];
    legs: NeighborLeg[];
    totalDistanceMeters: number;
    totalDurationSeconds: number;
    trafficAvailable: boolean;
}

/**
 * Ordena las paradas desde un punto inicial eligiendo siempre la mas cercana.
 * La matriz se consulta por lotes pequenos para aprovechar la cache.
 */
export async function nearestNeighbor(
    inicio: Coordinate,
    paradas: readonly NeighborStop[],
    matriz: DistanceMatrix,
): Promise<NeighborResult> {
    const pendientes = [...paradas];
    const orden: NeighborStop[] = [];
    const tramos: NeighborLeg[] = [];
    let actual = inicio;
    let actualId = "planta";
    let totalDistancia = 0;
    let totalDuracion = 0;
    let conTrafico = true;

    while (pendientes.length > 0) {
        const respuesta = await matriz.get({
            origins: [actual],
            destinations: pendientes.map((parada) => parada.coordinate),
        });
        const celdas = respuesta[0] ?? [];
        let mejorIndice = -1;
        let mejorDistancia = Number.POSITIVE_INFINITY;
        for (let indice = 0; indice < pendientes.length; indice += 1) {
            const distancia = celdas[indice]?.distanceMeters ?? Number.POSITIVE_INFINITY;
            if (distancia < mejorDistancia) {
                mejorDistancia = distancia;
                mejorIndice = indice;
            }
        }
        if (mejorIndice < 0) {
            throw new Error("No se pudo calcular la matriz de distancias.");
        }
        const elegida = pendientes[mejorIndice];
        const celda = celdas[mejorIndice];
        if (elegida === undefined || celda === undefined) {
            throw new Error("Parada seleccionada inexistente.");
        }
        pendientes.splice(mejorIndice, 1);
        orden.push(elegida);
        tramos.push({
            fromId: actualId,
            toId: elegida.id,
            distanceMeters: celda.distanceMeters,
            durationSeconds: celda.durationSeconds,
        });
        totalDistancia += celda.distanceMeters;
        totalDuracion += celda.durationSeconds;
        conTrafico = conTrafico && celda.trafficAvailable;
        actual = elegida.coordinate;
        actualId = elegida.id;
    }

    return {
        order: orden,
        legs: tramos,
        totalDistanceMeters: totalDistancia,
        totalDurationSeconds: totalDuracion,
        trafficAvailable: conTrafico,
    };
}
