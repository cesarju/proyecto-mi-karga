/**
 * POST /functions/v1/positions
 *
 * Ingreso idempotente de posiciones GPS. Valida JWT, rol de conductor y que
 * la ruta pertenezca a ese conductor; client_id evita duplicados por reintentos.
 */

import { authorizeRoles } from "../_shared/auth-roles.ts";
import type { AccountLookup, TokenVerifier } from "../_shared/auth.ts";
import {
    errorResponse,
    isSecureRequest,
    jsonResponse,
    methodNotAllowed,
    readJsonObject,
} from "../_shared/http.ts";
import { asTrimmedString, isUuid } from "../_shared/validation.ts";

export interface PositionInput {
    clientId: string;
    routeId: string;
    lat: number;
    lng: number;
    speed: number | null;
    recordedAt: string;
}

export interface PositionRecord {
    id: string;
    clientId: string;
    duplicate: boolean;
}

export interface ResolvedRouteOwner {
    routeId: string;
    owner: string | null;
}

export interface PositionsDeps {
    verifyToken: TokenVerifier;
    lookupAccount: AccountLookup;
    /** Acepta UUID o external_id de ruta/carga y devuelve el UUID canonico. */
    findRouteOwner: (identificador: string) => Promise<ResolvedRouteOwner | null>;
    insertPosition: (posicion: PositionInput, driverId: string) => Promise<PositionRecord>;
}

type Parsed<T> = { ok: true; value: T } | { ok: false; message: string };

function parsePosition(value: unknown): Parsed<PositionInput> {
    if (typeof value !== "object" || value === null || Array.isArray(value)) {
        return { ok: false, message: "Cada posicion debe ser un objeto." };
    }
    const entrada = value as Record<string, unknown>;
    const clientId = asTrimmedString(entrada["client_id"] ?? entrada["clientId"]);
    const routeId = asTrimmedString(entrada["route_id"] ?? entrada["routeId"]);
    const lat = Number(entrada["lat"]);
    const lng = Number(entrada["lng"]);
    const velocidadCruda = entrada["speed"];
    const speed = velocidadCruda === null || velocidadCruda === undefined
        ? null
        : Number(velocidadCruda);
    const recordedRaw = entrada["recorded_at"] ?? entrada["recordedAt"];

    if (clientId === null || !isUuid(clientId)) {
        return { ok: false, message: "client_id debe ser un UUID." };
    }
    if (routeId === null || routeId.length === 0) {
        return { ok: false, message: "route_id es obligatorio (UUID o external_id)." };
    }
    if (!Number.isFinite(lat) || lat < -90 || lat > 90) {
        return { ok: false, message: "lat fuera de rango." };
    }
    if (!Number.isFinite(lng) || lng < -180 || lng > 180) {
        return { ok: false, message: "lng fuera de rango." };
    }
    if (speed !== null && (!Number.isFinite(speed) || speed < 0)) {
        return { ok: false, message: "speed debe ser un numero no negativo." };
    }
    const milis = typeof recordedRaw === "number" && Number.isFinite(recordedRaw)
        ? (recordedRaw < 1e11 ? recordedRaw * 1_000 : recordedRaw)
        : typeof recordedRaw === "string"
        ? Date.parse(recordedRaw)
        : Number.NaN;
    if (!Number.isFinite(milis)) {
        return { ok: false, message: "recorded_at debe ser una fecha valida." };
    }
    return {
        ok: true,
        value: {
            clientId,
            routeId,
            lat,
            lng,
            speed,
            recordedAt: new Date(milis).toISOString(),
        },
    };
}

/** Fabricante puro del handler; todas las dependencias son inyectadas. */
export function createPositionsHandler(
    deps: PositionsDeps,
): (request: Request) => Promise<Response> {
    return async (request: Request): Promise<Response> => {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "insecure_request", "Se requiere HTTPS.");
        }
        if (request.method !== "POST") {
            return methodNotAllowed(["POST"]);
        }

        const autorizacion = await authorizeRoles(request, deps.verifyToken, deps.lookupAccount, [
            "driver",
        ]);
        if (!autorizacion.ok) {
            return autorizacion.response;
        }

        const cuerpo = await readJsonObject(request);
        if (cuerpo === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }
        const crudo: unknown = cuerpo["positions"] ?? cuerpo;
        const valores: unknown[] = Array.isArray(crudo) ? crudo : [crudo];
        if (valores.length === 0 || valores.length > 500) {
            return errorResponse(
                422,
                "invalid_batch",
                "El lote debe tener entre 1 y 500 posiciones.",
            );
        }

        const posiciones: PositionInput[] = [];
        for (const valor of valores) {
            const parseada = parsePosition(valor);
            if (!parseada.ok) {
                return errorResponse(422, "invalid_position", parseada.message);
            }
            posiciones.push(parseada.value);
        }

        const canonica = new Map<string, string>();
        const identificadores = new Set(posiciones.map((posicion) => posicion.routeId));
        for (const identificador of identificadores) {
            const resuelta = await deps.findRouteOwner(identificador);
            if (resuelta === null) {
                return errorResponse(404, "route_not_found", "La ruta no existe.");
            }
            if (resuelta.owner !== autorizacion.context.uid) {
                return errorResponse(403, "forbidden", "El conductor no es dueno de la ruta.");
            }
            canonica.set(identificador, resuelta.routeId);
        }

        const resultados: PositionRecord[] = [];
        try {
            for (const posicion of posiciones) {
                const routeId = canonica.get(posicion.routeId);
                if (routeId === undefined) {
                    throw new Error("Ruta no resuelta.");
                }
                resultados.push(
                    await deps.insertPosition(
                        { ...posicion, routeId },
                        autorizacion.context.uid,
                    ),
                );
            }
        } catch (error) {
            console.error("positions: error al insertar", error);
            return errorResponse(500, "internal_error", "No se pudieron guardar las posiciones.");
        }
        const duplicados = resultados.filter((resultado) => resultado.duplicate).length;
        if (!Array.isArray(crudo)) {
            const unico = resultados[0];
            return unico === undefined
                ? errorResponse(500, "internal_error", "No se guardo la posicion.")
                : jsonResponse(200, unico);
        }
        return jsonResponse(200, {
            saved: resultados.length - duplicados,
            duplicates: duplicados,
            results: resultados,
        });
    };
}
