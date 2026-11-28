// deno-lint-ignore-file require-await
/** Contrato de matriz de distancias y respaldo deterministico Haversine. */

import { haversineMeters } from "./geo.ts";
import type { Coordinate } from "./geo.ts";

/** Celda de una matriz origen-destino. */
export interface DistanceCell {
    distanceMeters: number;
    durationSeconds: number;
    trafficAvailable: boolean;
}

export interface DistanceMatrixRequest {
    origins: readonly Coordinate[];
    destinations: readonly Coordinate[];
}

/** Interfaz que deben implementar Google y el respaldo Haversine. */
export interface DistanceMatrix {
    get(request: DistanceMatrixRequest): Promise<DistanceCell[][]>;
}

/** Usa Google si responde y cae a Haversine ante cualquier fallo. */
export class FallbackDistanceMatrix implements DistanceMatrix {
    constructor(
        private readonly principal: DistanceMatrix,
        private readonly respaldo: DistanceMatrix,
    ) {}

    async get(request: DistanceMatrixRequest): Promise<DistanceCell[][]> {
        try {
            return await this.principal.get(request);
        } catch (error) {
            console.warn("distance-matrix: usando respaldo Haversine", error);
            return this.respaldo.get(request);
        }
    }
}

/**
 * Matriz de respaldo: distancia Haversine y duracion segun velocidad urbana.
 * Nunca reporta trafico disponible, por lo que la respuesta final lo indica.
 */
export class HaversineDistanceMatrix implements DistanceMatrix {
    constructor(private readonly velocidadKmH: number = 25) {}

    async get(request: DistanceMatrixRequest): Promise<DistanceCell[][]> {
        const metrosPorSegundo = Math.max(1, this.velocidadKmH) / 3.6;
        return request.origins.map((origen) =>
            request.destinations.map((destino) => {
                const distanceMeters = haversineMeters(origen, destino);
                return {
                    distanceMeters,
                    durationSeconds: distanceMeters / metrosPorSegundo,
                    trafficAvailable: false,
                };
            })
        );
    }
}
