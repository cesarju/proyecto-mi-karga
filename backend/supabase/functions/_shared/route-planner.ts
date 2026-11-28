/** Planificacion de orden de visita y ETA usando una matriz inyectada. */

import type { Coordinate } from "./geo.ts";
import type { DistanceMatrix } from "./distance-matrix.ts";
import { nearestNeighbor } from "./nearest-neighbor.ts";

export interface PlannerStop {
    id: string;
    establishmentId: string;
    coordinate: Coordinate;
    status?: string;
    seq?: number;
    distanceMeters?: number;
    etaSeconds?: number;
}

export interface PlannedStop extends PlannerStop {
    seq: number;
    status: string;
    distanceMeters: number;
    etaSeconds: number;
}

export interface RoutePlan {
    stops: PlannedStop[];
    totalKm: number;
    totalMinutes: number;
    trafficAvailable: boolean;
}

export interface PlanOptions {
    velocidadKmH?: number;
    horaSalidaEpochSegundos?: number;
}

/** Elimina paradas repetidas de un mismo establecimiento (una sola visita). */
export function deduplicarPorEstablecimiento(paradas: readonly PlannerStop[]): PlannerStop[] {
    const vistos = new Set<string>();
    return paradas.filter((parada) => {
        if (vistos.has(parada.establishmentId)) {
            return false;
        }
        vistos.add(parada.establishmentId);
        return true;
    });
}

/** Orden y ETA relativos desde un punto inicial. */
export async function planRoute(
    inicio: Coordinate,
    paradas: readonly PlannerStop[],
    matriz: DistanceMatrix,
    _opciones: PlanOptions = {},
): Promise<RoutePlan> {
    const unicas = deduplicarPorEstablecimiento(paradas);
    const recorrido = await nearestNeighbor(
        inicio,
        unicas.map((parada) => ({ id: parada.id, coordinate: parada.coordinate })),
        matriz,
    );
    let acumulado = 0;
    const ordenadas: PlannedStop[] = recorrido.order.map((parada, indice) => {
        const original = unicas.find((entrada) => entrada.id === parada.id);
        const tramo = recorrido.legs[indice];
        acumulado += tramo?.durationSeconds ?? 0;
        return {
            ...(original ?? {
                id: parada.id,
                establishmentId: parada.id,
                coordinate: parada.coordinate,
            }),
            seq: indice + 1,
            status: original?.status ?? "pending",
            distanceMeters: tramo?.distanceMeters ?? 0,
            etaSeconds: acumulado,
        };
    });
    return {
        stops: ordenadas,
        totalKm: Math.round((recorrido.totalDistanceMeters / 1_000) * 100) / 100,
        totalMinutes: Math.round(recorrido.totalDurationSeconds / 60),
        trafficAvailable: recorrido.trafficAvailable,
    };
}

/**
 * Recalcula SOLO las paradas pendientes; las entregadas/en curso conservan su
 * posicion y estado. El numero de secuencia de las pendientes continua despues
 * de las fijas para no alterar el historial.
 */
export async function planPendingOnly(
    posicion: Coordinate,
    paradas: readonly PlannerStop[],
    matriz: DistanceMatrix,
): Promise<RoutePlan> {
    const fijas = paradas.filter((parada) => (parada.status ?? "pending") !== "pending");
    const pendientes = deduplicarPorEstablecimiento(
        paradas.filter((parada) => (parada.status ?? "pending") === "pending"),
    );
    const planPendientes = await planRoute(posicion, pendientes, matriz);
    const ultimaSecuenciaFija = fijas.reduce(
        (maximo, parada) => Math.max(maximo, parada.seq ?? 0),
        0,
    );
    const combinadas: PlannedStop[] = [
        ...fijas.map((parada) => ({
            ...parada,
            seq: parada.seq ?? 0,
            status: parada.status ?? "pending",
            distanceMeters: parada.distanceMeters ?? 0,
            etaSeconds: parada.etaSeconds ?? 0,
        })),
        ...planPendientes.stops.map((parada, indice) => ({
            ...parada,
            seq: ultimaSecuenciaFija + indice + 1,
        })),
    ].sort((a, b) => a.seq - b.seq);
    return {
        stops: combinadas,
        totalKm: Math.round(
            ((fijas.reduce((suma, parada) => suma + (parada.distanceMeters ?? 0), 0) +
                planPendientes.totalKm * 1_000) /
                1_000) *
                100,
        ) / 100,
        totalMinutes: Math.round(
            (fijas.reduce((suma, parada) => suma + (parada.etaSeconds ?? 0), 0) +
                planPendientes.totalMinutes * 60) /
                60,
        ),
        trafficAvailable: planPendientes.trafficAvailable,
    };
}

/**
 * Dos alternativas: la optima y una que evita la primera parada mas cercana
 * (segundo vecino como primera visita).
 */
export async function planAlternatives(
    inicio: Coordinate,
    paradas: readonly PlannerStop[],
    matriz: DistanceMatrix,
): Promise<RoutePlan[]> {
    const unicas = deduplicarPorEstablecimiento(paradas);
    if (unicas.length === 0) {
        return [];
    }
    const primera = await planRoute(inicio, unicas, matriz);
    const primeraId = primera.stops[0]?.id ?? null;
    const sinPrimera = unicas.filter((parada) => parada.id !== primeraId);
    const alternativa = await planRoute(inicio, sinPrimera, matriz);
    return [primera, alternativa];
}
