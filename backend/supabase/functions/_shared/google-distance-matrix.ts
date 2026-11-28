/** Matriz de distancias de Google Maps. La clave se inyecta desde la Edge Function. */

import type { Coordinate } from "./geo.ts";
import type { DistanceCell, DistanceMatrix, DistanceMatrixRequest } from "./distance-matrix.ts";

interface GoogleElement {
    status: string;
    distance?: { value: number };
    duration?: { value: number };
    duration_in_traffic?: { value: number };
}

interface GoogleResponse {
    status: string;
    error_message?: string;
    rows: Array<{ elements: GoogleElement[] }>;
}

/** Implementacion real; usa la clave de servidor quellega como parametro. */
export class GoogleDistanceMatrix implements DistanceMatrix {
    constructor(
        private readonly apiKey: string,
        private readonly fetchImpl: typeof fetch = fetch,
        private readonly maxElementos: number = 100,
    ) {}

    async get(request: DistanceMatrixRequest): Promise<DistanceCell[][]> {
        if (this.apiKey.length === 0) {
            throw new Error("GOOGLE_MAPS_SERVER_KEY no configurada.");
        }
        const resultado: DistanceCell[][] = request.origins.map(() => []);
        const pares: Array<
            { fila: number; columna: number; origen: Coordinate; destino: Coordinate }
        > = [];

        for (let fila = 0; fila < request.origins.length; fila += 1) {
            const origen = request.origins[fila];
            if (origen === undefined) {
                continue;
            }
            for (let columna = 0; columna < request.destinations.length; columna += 1) {
                const destino = request.destinations[columna];
                if (destino === undefined) {
                    continue;
                }
                pares.push({ fila, columna, origen, destino });
            }
            resultado[fila] = request.destinations.map(() => ({
                distanceMeters: 0,
                durationSeconds: 0,
                trafficAvailable: false,
            }));
        }

        for (let inicio = 0; inicio < pares.length; inicio += this.maxElementos) {
            const lote = pares.slice(inicio, inicio + this.maxElementos);
            const origenes = lote.map((par) => par.origen);
            const destinos = lote.map((par) => par.destino);
            const celdas = await this.consultar(origenes, destinos);
            for (let indice = 0; indice < lote.length; indice += 1) {
                const par = lote[indice];
                const celda = celdas[indice];
                if (par === undefined || celda === undefined) {
                    throw new Error("Respuesta incompleta de Google Distance Matrix.");
                }
                const fila = resultado[par.fila];
                if (fila === undefined) {
                    throw new Error("Fila de matriz inexistente.");
                }
                fila[par.columna] = celda;
            }
        }
        return resultado;
    }

    private async consultar(
        origenes: readonly Coordinate[],
        destinos: readonly Coordinate[],
    ): Promise<DistanceCell[]> {
        const url = new URL("https://maps.googleapis.com/maps/api/distancematrix/json");
        url.searchParams.set("origins", origenes.map((p) => `${p.lat},${p.lng}`).join("|"));
        url.searchParams.set("destinations", destinos.map((p) => `${p.lat},${p.lng}`).join("|"));
        url.searchParams.set("mode", "driving");
        url.searchParams.set("departure_time", "now");
        url.searchParams.set("units", "metric");
        url.searchParams.set("key", this.apiKey);

        const respuesta = await this.fetchImpl(url.toString());
        if (!respuesta.ok) {
            throw new Error(`Google Distance Matrix respondio ${respuesta.status}.`);
        }
        const datos = (await respuesta.json()) as GoogleResponse;
        if (datos.status !== "OK") {
            throw new Error(datos.error_message ?? `Google Distance Matrix: ${datos.status}.`);
        }
        return destinos.map((_destino, indice) => {
            const elemento = datos.rows[0]?.elements[indice];
            if (elemento === undefined || elemento.status !== "OK") {
                throw new Error("Google Distance Matrix no devolvio una ruta valida.");
            }
            const distancia = elemento.distance?.value ?? 0;
            const trafico = elemento.duration_in_traffic?.value;
            return {
                distanceMeters: distancia,
                durationSeconds: trafico ?? elemento.duration?.value ?? 0,
                trafficAvailable: trafico !== undefined,
            };
        });
    }
}
