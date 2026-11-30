/**
 * Edge Functions de rutas:
 *   POST /routes/optimize      -> orden de visita y ETA (una parada por tienda)
 *   POST /routes/recalculate   -> solo cambio relevante; reordena pendientes
 *   GET  /routes/alternatives  -> alternativas e indicador traffic_unavailable
 *   GET  /routes/geometry      -> polilinea vial con fallback a linea recta
 */

import { authorizeRoles } from "../_shared/auth-roles.ts";
import type { AccountLookup, TokenVerifier } from "../_shared/auth.ts";
import { detectRelevantChange } from "../_shared/change-detector.ts";
import type { DistanceMatrix } from "../_shared/distance-matrix.ts";
import type { Coordinate } from "../_shared/geo.ts";
import type { GeometryProvider } from "../_shared/google-routes.ts";
import {
    errorResponse,
    isSecureRequest,
    jsonResponse,
    methodNotAllowed,
    readJsonObject,
} from "../_shared/http.ts";
import { planAlternatives, planPendingOnly, planRoute } from "../_shared/route-planner.ts";
import type { PlannedStop, PlannerStop } from "../_shared/route-planner.ts";
import { asTrimmedString } from "../_shared/validation.ts";
import type { Role } from "../_shared/validation.ts";

export interface RouteData {
    id: string;
    version: number;
    status: string;
    plant: Coordinate;
    stops: PlannerStop[];
}

export interface RoutesDeps {
    verifyToken: TokenVerifier;
    lookupAccount: AccountLookup;
    matrix: DistanceMatrix;
    /** Geometria vial; si falla, el endpoint devuelve la linea recta. */
    geometry: GeometryProvider;
    /** Acepta UUID o external_id de ruta/carga. */
    getRoute: (identificador: string) => Promise<RouteData | null>;
    isRouteOwner: (identificador: string, uid: string) => Promise<boolean>;
    saveRecalculation: (
        routeId: string,
        version: number,
        stops: readonly PlannedStop[],
        totalKm: number,
        reason: string,
        calcMs: number,
    ) => Promise<void>;
    now: () => number;
    /** Secreto compartido para llamadas internas entre Edge Functions. */
    internalSecret?: string;
}

type Parsed<T> = { ok: true; value: T } | { ok: false; message: string };

function parseCoordinate(value: unknown, nombre: string): Parsed<Coordinate> {
    if (typeof value !== "object" || value === null || Array.isArray(value)) {
        return { ok: false, message: `${nombre} debe tener lat y lng.` };
    }
    const entrada = value as Record<string, unknown>;
    const lat = Number(entrada["lat"]);
    const lng = Number(entrada["lng"]);
    if (
        !Number.isFinite(lat) || lat < -90 || lat > 90 || !Number.isFinite(lng) || lng < -180 ||
        lng > 180
    ) {
        return { ok: false, message: `${nombre} fuera de rango.` };
    }
    return { ok: true, value: { lat, lng } };
}

function parseStops(value: unknown): Parsed<PlannerStop[]> {
    if (!Array.isArray(value) || value.length === 0 || value.length > 500) {
        return { ok: false, message: "stops debe ser un arreglo de 1 a 500 paradas." };
    }
    const resultado: PlannerStop[] = [];
    for (const [indice, crudo] of value.entries()) {
        const parseada = parseCoordinate(crudo, `stops[${indice}]`);
        if (!parseada.ok) {
            return parseada;
        }
        if (typeof crudo !== "object" || crudo === null || Array.isArray(crudo)) {
            return { ok: false, message: "Parada invalida." };
        }
        const entrada = crudo as Record<string, unknown>;
        const establecimientoId = asTrimmedString(
            entrada["establecimiento_id"] ?? entrada["establishmentId"] ?? entrada["store_id"],
        );
        const id = asTrimmedString(entrada["id"]) ?? `stop-${indice + 1}`;
        resultado.push({
            id,
            establishmentId: establecimientoId ?? id,
            coordinate: parseada.value,
            status: asTrimmedString(entrada["status"]) ?? "pending",
        });
    }
    return { ok: true, value: resultado };
}

function etaAbsoluto(horaSalida: number, segundos: number): string {
    return new Date(horaSalida + segundos * 1_000).toISOString();
}

function serializarPlan(
    plan: {
        stops: PlannedStop[];
        totalKm: number;
        totalMinutes: number;
        trafficAvailable: boolean;
    },
    horaSalida: number,
) {
    return {
        order: plan.stops.map((parada) => ({
            id: parada.id,
            establishmentId: parada.establishmentId,
            seq: parada.seq,
            distanceMeters: Math.round(parada.distanceMeters),
            eta: etaAbsoluto(horaSalida, parada.etaSeconds),
            status: parada.status,
        })),
        totalKm: plan.totalKm,
        etaMinutes: plan.totalMinutes,
        trafficUnavailable: !plan.trafficAvailable,
    };
}

/** Fabricante puro del handler de rutas. */
export function createRoutesHandler(deps: RoutesDeps): (request: Request) => Promise<Response> {
    return async (request: Request): Promise<Response> => {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "insecure_request", "Se requiere HTTPS.");
        }
        const ruta = new URL(request.url).pathname;
        const esOptimize = ruta.endsWith("/routes/optimize");
        const esRecalculate = ruta.endsWith("/routes/recalculate");
        const esAlternatives = ruta.endsWith("/routes/alternatives");
        const esGeometry = ruta.endsWith("/routes/geometry");
        if (!esOptimize && !esRecalculate && !esAlternatives && !esGeometry) {
            return errorResponse(404, "not_found", "Endpoint no encontrado.");
        }
        const metodo = esAlternatives || esGeometry ? "GET" : "POST";
        if (request.method !== metodo) {
            return methodNotAllowed([metodo]);
        }

        const permitidos: readonly Role[] = esOptimize
            ? ["logistics", "admin"]
            : ["driver", "logistics", "admin"];
        const cabeceraInterna = request.headers.get("x-mikarga-internal");
        const llamadaInterna = deps.internalSecret !== undefined &&
            cabeceraInterna === deps.internalSecret &&
            esRecalculate;
        const autorizacion = llamadaInterna
            ? {
                ok: true as const,
                context: { uid: "", role: "logistics" as const },
            }
            : await authorizeRoles(
                request,
                deps.verifyToken,
                deps.lookupAccount,
                permitidos,
            );
        if (!autorizacion.ok) {
            return autorizacion.response;
        }

        if (esOptimize) {
            const cuerpo = await readJsonObject(request);
            if (cuerpo === null) {
                return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
            }
            const planta = parseCoordinate(cuerpo["plant"] ?? cuerpo["planta"], "plant");
            if (!planta.ok) {
                return errorResponse(422, "invalid_plant", planta.message);
            }
            const paradas = parseStops(cuerpo["stops"] ?? cuerpo["paradas"]);
            if (!paradas.ok) {
                return errorResponse(422, "invalid_stops", paradas.message);
            }
            const horaSalida = deps.now();
            const plan = await planRoute(planta.value, paradas.value, deps.matrix);
            return jsonResponse(200, serializarPlan(plan, horaSalida));
        }

        const cuerpo = esAlternatives || esGeometry ? null : await readJsonObject(request);
        if (!esAlternatives && !esGeometry && cuerpo === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }
        const routeId = esAlternatives || esGeometry
            ? asTrimmedString(new URL(request.url).searchParams.get("route_id"))
            : asTrimmedString(cuerpo?.["route_id"] ?? cuerpo?.["routeId"]);
        if (routeId === null || routeId.length === 0) {
            return errorResponse(
                422,
                "invalid_route_id",
                "route_id es obligatorio (UUID o external_id).",
            );
        }
        const rutaGuardada = await deps.getRoute(routeId);
        if (rutaGuardada === null) {
            return errorResponse(404, "route_not_found", "La ruta no existe.");
        }
        if (autorizacion.context.role === "driver") {
            const dueno = await deps.isRouteOwner(routeId, autorizacion.context.uid);
            if (!dueno) {
                return errorResponse(403, "forbidden", "El conductor no es dueno de la ruta.");
            }
        }

        if (esGeometry) {
            const destinos = rutaGuardada.stops.map((parada) => parada.coordinate);
            const calculada = await deps.geometry.compute(rutaGuardada.plant, destinos);
            const puntos = calculada?.points ?? [rutaGuardada.plant, ...destinos];
            return jsonResponse(200, {
                available: calculada !== null,
                points: puntos.map((punto) => ({ lat: punto.lat, lng: punto.lng })),
                encodedPolyline: calculada?.encodedPolyline ?? "",
                distanceMeters: calculada?.distanceMeters ?? 0,
                durationSeconds: calculada?.durationSeconds ?? 0,
                fallback: calculada === null,
                source: calculada === null ? null : deps.geometry.source?.() ?? null,
                diagnostico: calculada === null ? deps.geometry.diagnostico?.() ?? null : null,
                generatedAt: new Date(deps.now()).toISOString(),
            });
        }

        if (esAlternatives) {
            const planes = await planAlternatives(
                rutaGuardada.plant,
                rutaGuardada.stops,
                deps.matrix,
            );
            const horaSalida = deps.now();
            return jsonResponse(200, {
                alternatives: planes.map((plan) => serializarPlan(plan, horaSalida)),
                trafficUnavailable: planes.every((plan) => !plan.trafficAvailable),
            });
        }

        if (cuerpo === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }
        const posicion = parseCoordinate(cuerpo["position"], "position");
        if (!posicion.ok) {
            return errorResponse(422, "invalid_position", posicion.message);
        }
        const crudas = cuerpo["positions"];
        const historial: unknown[] = Array.isArray(crudas) ? crudas : [cuerpo["position"]];
        const posiciones: Array<{ coordinate: Coordinate }> = [];
        for (const cruda of historial) {
            const parseada = parseCoordinate(cruda, "positions");
            if (parseada.ok) {
                posiciones.push({ coordinate: parseada.value });
            }
        }
        const crudoEta = cuerpo["eta_shift_minutes"] ?? cuerpo["etaShiftMinutes"];
        const etaShiftMinutes = typeof crudoEta === "number" && Number.isFinite(crudoEta)
            ? Math.abs(crudoEta)
            : 0;
        const inicio = deps.now();
        const desvio = detectRelevantChange({
            plannedPath: [rutaGuardada.plant, ...rutaGuardada.stops.map((p) => p.coordinate)],
            positions: posiciones,
            highSeverityIncident: cuerpo["high_severity_incident"] === true,
            loadChanged: cuerpo["load_changed"] === true,
            etaShiftMinutes,
        });
        if (!desvio.relevant) {
            return jsonResponse(200, {
                recalculated: false,
                version: rutaGuardada.version,
                reason: null,
                calcMs: Math.max(0, deps.now() - inicio),
                trafficUnavailable: true,
            });
        }
        const plan = await planPendingOnly(posicion.value, rutaGuardada.stops, deps.matrix);
        const calcMs = Math.max(0, deps.now() - inicio);
        const nuevaVersion = rutaGuardada.version + 1;
        const motivo = desvio.reasons.join(",");
        await deps.saveRecalculation(
            routeId,
            nuevaVersion,
            plan.stops,
            plan.totalKm,
            motivo,
            calcMs,
        );
        return jsonResponse(200, {
            recalculated: true,
            version: nuevaVersion,
            reason: motivo,
            calcMs,
            ...serializarPlan(plan, deps.now()),
        });
    };
}
