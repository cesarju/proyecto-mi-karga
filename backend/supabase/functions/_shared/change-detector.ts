/** Deteccion de cambios relevantes que justifican un recalculo de ruta. */

import { distanceToPolyline } from "./geo.ts";
import type { Coordinate } from "./geo.ts";

export const UMBRAL_DESVIO_METROS = 300;
/** RN-15: un cambio de ETA de 15 minutos o mas se considera critico. */
export const UMBRAL_ETA_MINUTOS = 15;

export type ChangeReason =
    | "deviation"
    | "high_severity_incident"
    | "load_change"
    | "eta_shift";

export interface ChangePosition {
    coordinate: Coordinate;
    recordedAt?: string | number;
}

export interface ChangeDetectionInput {
    plannedPath: readonly Coordinate[];
    positions: readonly ChangePosition[];
    highSeverityIncident?: boolean;
    loadChanged?: boolean;
    deviationMeters?: number;
    /** Diferencia absoluta entre el ETA planificado y el estimado, en minutos. */
    etaShiftMinutes?: number;
}

export interface ChangeDetectionResult {
    relevant: boolean;
    reasons: ChangeReason[];
    deviationMeters: number;
}

/**
 * Un desvio solo es relevante cuando DOS posiciones consecutivas estan
 * fuera del umbral. Una sola lectura (ruido GPS) nunca dispara recalculo.
 */
export function detectRelevantChange(input: ChangeDetectionInput): ChangeDetectionResult {
    const umbral = input.deviationMeters ?? UMBRAL_DESVIO_METROS;
    const reasons: ChangeReason[] = [];
    let maxima = 0;
    let consecutivas = 0;

    for (const posicion of input.positions) {
        const distancia = distanceToPolyline(posicion.coordinate, input.plannedPath);
        maxima = Math.max(maxima, distancia);
        if (distancia > umbral) {
            consecutivas += 1;
        } else {
            consecutivas = 0;
        }
    }

    if (consecutivas >= 2) {
        reasons.push("deviation");
    }
    if (input.highSeverityIncident === true) {
        reasons.push("high_severity_incident");
    }
    if (input.loadChanged === true) {
        reasons.push("load_change");
    }
    if (Math.abs(input.etaShiftMinutes ?? 0) >= UMBRAL_ETA_MINUTOS) {
        reasons.push("eta_shift");
    }

    return { relevant: reasons.length > 0, reasons, deviationMeters: maxima };
}
