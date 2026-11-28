/** Cache en memoria de celdas de la matriz de distancias entre establecimientos. */

import type { Coordinate } from "./geo.ts";
import type { DistanceCell, DistanceMatrix, DistanceMatrixRequest } from "./distance-matrix.ts";

export interface DistanceCache {
    get(key: string): DistanceCell | undefined;
    set(key: string, value: DistanceCell): void;
}

/** Clave estable para un par origen-destino (4 decimales ~ 11 m). */
export function cellKey(origen: Coordinate, destino: Coordinate): string {
    const redondear = (valor: number): string => valor.toFixed(4);
    return `${redondear(origen.lat)},${redondear(origen.lng)}|${redondear(destino.lat)},${
        redondear(destino.lng)
    }`;
}

/** Cache LRU simple con vencimiento; suficiente mientras vive la instancia. */
export class MemoryDistanceCache implements DistanceCache {
    private readonly entradas = new Map<string, { valor: DistanceCell; expira: number }>();

    constructor(
        private readonly ttlMs: number = 30 * 60 * 1000,
        private readonly maxEntradas: number = 5_000,
    ) {}

    get(key: string): DistanceCell | undefined {
        const entrada = this.entradas.get(key);
        if (entrada === undefined) {
            return undefined;
        }
        if (entrada.expira <= Date.now()) {
            this.entradas.delete(key);
            return undefined;
        }
        this.entradas.delete(key);
        this.entradas.set(key, entrada);
        return entrada.valor;
    }

    set(key: string, valor: DistanceCell): void {
        this.entradas.delete(key);
        this.entradas.set(key, { valor, expira: Date.now() + this.ttlMs });
        while (this.entradas.size > this.maxEntradas) {
            const masAntigua = this.entradas.keys().next().value;
            if (masAntigua === undefined) {
                return;
            }
            this.entradas.delete(masAntigua);
        }
    }
}

/** Decorador que responde desde cache y delega solo las celdas faltantes. */
export class CachedDistanceMatrix implements DistanceMatrix {
    constructor(
        private readonly delegate: DistanceMatrix,
        private readonly cache: DistanceCache,
    ) {}

    async get(request: DistanceMatrixRequest): Promise<DistanceCell[][]> {
        const resultado: DistanceCell[][] = [];
        const faltantes: Array<
            { fila: number; columna: number; origen: Coordinate; destino: Coordinate }
        > = [];

        for (let fila = 0; fila < request.origins.length; fila += 1) {
            const origen = request.origins[fila];
            const celdas: DistanceCell[] = [];
            if (origen === undefined) {
                resultado.push(celdas);
                continue;
            }
            for (let columna = 0; columna < request.destinations.length; columna += 1) {
                const destino = request.destinations[columna];
                if (destino === undefined) {
                    throw new Error("Destino invalido en la matriz de distancias.");
                }
                const enCache = this.cache.get(cellKey(origen, destino));
                if (enCache === undefined) {
                    faltantes.push({ fila, columna, origen, destino });
                    celdas.push({ distanceMeters: 0, durationSeconds: 0, trafficAvailable: false });
                } else {
                    celdas.push(enCache);
                }
            }
            resultado.push(celdas);
        }

        if (faltantes.length === 0) {
            return resultado;
        }

        const origenes = faltantes.map((entrada) => entrada.origen);
        const destinos = faltantes.map((entrada) => entrada.destino);
        const calculadas = await this.delegate.get({ origins: origenes, destinations: destinos });

        for (let indice = 0; indice < faltantes.length; indice += 1) {
            const entrada = faltantes[indice];
            const celda = calculadas[indice]?.[0];
            if (entrada === undefined || celda === undefined) {
                throw new Error("La matriz de distancias devolvio menos celdas de las esperadas.");
            }
            this.cache.set(cellKey(entrada.origen, entrada.destino), celda);
            const fila = resultado[entrada.fila];
            if (fila === undefined) {
                throw new Error("Fila de matriz inexistente.");
            }
            fila[entrada.columna] = celda;
        }
        return resultado;
    }
}
