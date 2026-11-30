/**
 * Edge Function `dashboard` (FASE B5): un unico endpoint POST con una accion.
 *
 * La logica es pura: index.ts inyecta la verificacion del ID token de Firebase,
 * la busqueda del perfil, el cliente de RPC y el firmador de evidencias.
 * Todas las respuestas de error usan { error: { code, message } }.
 */

import { authorizeRoles } from "../_shared/auth-roles.ts";
import type { AccountLookup, TokenVerifier } from "../_shared/auth.ts";
import {
    applyCors,
    corsPreflight,
    createCorsPolicy,
    errorResponse,
    isSecureRequest,
    jsonResponse,
    methodNotAllowed,
    readJsonObject,
} from "../_shared/http.ts";
import type { CorsOptions, CorsPolicy } from "../_shared/http.ts";
import { asTrimmedString, isUuid } from "../_shared/validation.ts";
import type { Role } from "../_shared/validation.ts";

export type DeliveryStatus = "pending" | "completed" | "partial" | "failed";
export type PeriodBucket = "day" | "week" | "month";

export interface RpcResult {
    data: unknown;
    error: { message: string } | null;
}

export interface DashboardDeps {
    verifyToken: TokenVerifier;
    lookupAccount: AccountLookup;
    displayName(uid: string): Promise<string | null>;
    rpc(name: string, args: Record<string, unknown>): Promise<RpcResult>;
    signedUrl(path: string): Promise<string>;
    cors?: CorsOptions;
}

export type DashboardCorsPolicy = CorsPolicy;

export interface FleetDriver {
    driverId: string;
    driverName: string | null;
    vehicleId: string | null;
    plate: string | null;
    loadId: string | null;
    routeId: string | null;
    version: number;
    lat: number | null;
    lng: number | null;
    speed: number | null;
    recordedAt: string | null;
    nextStopId: string | null;
    nextStoreName: string | null;
    eta: string | null;
}

export interface FleetResponse {
    drivers: FleetDriver[];
    totals: { active: number; available: number; outOfService: number };
}

export interface DeliveryRow {
    id: string;
    status: DeliveryStatus;
    storeName: string | null;
    driverName: string | null;
    loadId: string | null;
    routeId: string | null;
    seq: number | null;
    eta: string | null;
    createdAt: string;
    evidencePath: string | null;
    signaturePath: string | null;
    receivedBy: string | null;
}

export interface DeliveryItem {
    productName: string | null;
    qtyDelivered: number;
    qtyPending: number;
}

export interface DeliveryIncident {
    type: string | null;
    severity: string | null;
    description: string | null;
    createdAt: string | null;
}

export interface DeliveryDetail {
    id: string;
    status: DeliveryStatus;
    storeName: string | null;
    driverName: string | null;
    loadId: string | null;
    routeId: string | null;
    createdAt: string;
    receivedBy: string | null;
    evidencePath: string | null;
    signaturePath: string | null;
    items: DeliveryItem[];
    incidents: DeliveryIncident[];
}

export interface Summary {
    total: number;
    completed: number;
    pending: number;
    partial: number;
    failed: number;
    distanceKm: number;
    durationMinutes: number;
    onTime: number;
    late: number;
}

export interface Period {
    period: string;
    total: number;
    completed: number;
    pending: number;
    partial: number;
    failed: number;
    distanceKm: number;
    durationMinutes: number;
}

export interface DriverPerformance {
    driverId: string;
    driverName: string | null;
    total: number;
    completed: number;
    partial: number;
    failed: number;
    distanceKm: number;
    durationMinutes: number;
    highIncidents: number;
    completionRate: number;
}

const ACTIONS = [
    "session",
    "fleet",
    "deliveries",
    "deliveryDetail",
    "reportSummary",
    "reportPeriods",
    "driverPerformance",
] as const;

type Action = (typeof ACTIONS)[number];

const DELIVERY_STATUSES: readonly string[] = ["pending", "completed", "partial", "failed"];
const BUCKETS: readonly string[] = ["day", "week", "month"];
const ISO_DATE =
    /^\d{4}-\d{2}-\d{2}(?:[Tt ]\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?(?:Z|[+-]\d{2}:\d{2})?)?$/;

function asRecord(value: unknown): Record<string, unknown> | null {
    return typeof value === "object" && value !== null && !Array.isArray(value)
        ? value as Record<string, unknown>
        : null;
}

function asNullableString(value: unknown): string | null {
    if (value === null || value === undefined) {
        return null;
    }
    return typeof value === "string" ? value : null;
}

function asNumber(value: unknown): number | null {
    return typeof value === "number" && Number.isFinite(value) ? value : null;
}

function numberOrZero(value: unknown): number {
    return asNumber(value) ?? 0;
}

function asArray(value: unknown): unknown[] {
    return Array.isArray(value) ? value : [];
}

function parseDate(value: unknown): string | null {
    const text = asTrimmedString(value);
    if (text === null || !ISO_DATE.test(text)) {
        return null;
    }
    const time = Date.parse(text);
    return Number.isFinite(time) ? new Date(time).toISOString() : null;
}

function parseBucket(value: unknown): PeriodBucket | null {
    if (value === undefined || value === null) {
        return "day";
    }
    const text = asTrimmedString(value)?.toLowerCase() ?? null;
    return text !== null && BUCKETS.includes(text) ? text as PeriodBucket : null;
}

function parseFleetDriver(value: unknown): FleetDriver | null {
    const row = asRecord(value);
    const driverId = asNullableString(row?.driverId);
    if (row === null || driverId === null) {
        return null;
    }
    return {
        driverId,
        driverName: asNullableString(row.driverName),
        vehicleId: asNullableString(row.vehicleId),
        plate: asNullableString(row.plate),
        loadId: asNullableString(row.loadId),
        routeId: asNullableString(row.routeId),
        version: numberOrZero(row.version),
        lat: asNumber(row.lat),
        lng: asNumber(row.lng),
        speed: asNumber(row.speed),
        recordedAt: asNullableString(row.recordedAt),
        nextStopId: asNullableString(row.nextStopId),
        nextStoreName: asNullableString(row.nextStoreName),
        eta: asNullableString(row.eta),
    };
}

function parseFleet(value: unknown): FleetResponse {
    const root = asRecord(value);
    const totals = asRecord(root?.totals);
    return {
        drivers: asArray(root?.drivers)
            .map(parseFleetDriver)
            .filter((row): row is FleetDriver => row !== null),
        totals: {
            active: numberOrZero(totals?.active),
            available: numberOrZero(totals?.available),
            outOfService: numberOrZero(totals?.outOfService),
        },
    };
}

function parseDeliveryRow(value: unknown): DeliveryRow | null {
    const row = asRecord(value);
    const id = asNullableString(row?.id);
    const status = asNullableString(row?.status);
    if (row === null || id === null || status === null || !DELIVERY_STATUSES.includes(status)) {
        return null;
    }
    return {
        id,
        status: status as DeliveryStatus,
        storeName: asNullableString(row.storeName),
        driverName: asNullableString(row.driverName),
        loadId: asNullableString(row.loadId),
        routeId: asNullableString(row.routeId),
        seq: asNumber(row.seq),
        eta: asNullableString(row.eta),
        createdAt: asNullableString(row.createdAt) ?? "",
        evidencePath: asNullableString(row.evidencePath),
        signaturePath: asNullableString(row.signaturePath),
        receivedBy: asNullableString(row.receivedBy),
    };
}

function parseItem(value: unknown): DeliveryItem | null {
    const row = asRecord(value);
    if (row === null) {
        return null;
    }
    return {
        productName: asNullableString(row.productName),
        qtyDelivered: numberOrZero(row.qtyDelivered),
        qtyPending: numberOrZero(row.qtyPending),
    };
}

function parseIncident(value: unknown): DeliveryIncident | null {
    const row = asRecord(value);
    if (row === null) {
        return null;
    }
    return {
        type: asNullableString(row.type),
        severity: asNullableString(row.severity),
        description: asNullableString(row.description),
        createdAt: asNullableString(row.createdAt),
    };
}

function parseDetail(value: unknown): DeliveryDetail | null {
    const root = asRecord(value);
    const row = asRecord(root?.delivery);
    const id = asNullableString(row?.id);
    const status = asNullableString(row?.status);
    if (row === null || id === null || status === null || !DELIVERY_STATUSES.includes(status)) {
        return null;
    }
    return {
        id,
        status: status as DeliveryStatus,
        storeName: asNullableString(row.storeName),
        driverName: asNullableString(row.driverName),
        loadId: asNullableString(row.loadId),
        routeId: asNullableString(row.routeId),
        createdAt: asNullableString(row.createdAt) ?? "",
        receivedBy: asNullableString(row.receivedBy),
        evidencePath: asNullableString(row.evidencePath),
        signaturePath: asNullableString(row.signaturePath),
        items: asArray(row.items)
            .map(parseItem)
            .filter((item): item is DeliveryItem => item !== null),
        incidents: asArray(row.incidents)
            .map(parseIncident)
            .filter((incident): incident is DeliveryIncident => incident !== null),
    };
}

function parseSummary(value: unknown): Summary {
    const root = asRecord(value);
    const row = asRecord(root?.summary);
    return {
        total: numberOrZero(row?.total),
        completed: numberOrZero(row?.completed),
        pending: numberOrZero(row?.pending),
        partial: numberOrZero(row?.partial),
        failed: numberOrZero(row?.failed),
        distanceKm: numberOrZero(row?.distanceKm),
        durationMinutes: numberOrZero(row?.durationMinutes),
        onTime: numberOrZero(row?.onTime),
        late: numberOrZero(row?.late),
    };
}

function parsePeriods(value: unknown): Period[] {
    const root = asRecord(value);
    return asArray(root?.periods)
        .map((valuePeriodo) => {
            const row = asRecord(valuePeriodo);
            const period = asNullableString(row?.period);
            if (row === null || period === null) {
                return null;
            }
            return {
                period,
                total: numberOrZero(row.total),
                completed: numberOrZero(row.completed),
                pending: numberOrZero(row.pending),
                partial: numberOrZero(row.partial),
                failed: numberOrZero(row.failed),
                distanceKm: numberOrZero(row.distanceKm),
                durationMinutes: numberOrZero(row.durationMinutes),
            };
        })
        .filter((period): period is Period => period !== null);
}

function parseDriverPerformance(value: unknown): DriverPerformance[] {
    const root = asRecord(value);
    return asArray(root?.drivers)
        .map((valueConductor) => {
            const row = asRecord(valueConductor);
            const driverId = asNullableString(row?.driverId);
            if (row === null || driverId === null) {
                return null;
            }
            return {
                driverId,
                driverName: asNullableString(row.driverName),
                total: numberOrZero(row.total),
                completed: numberOrZero(row.completed),
                partial: numberOrZero(row.partial),
                failed: numberOrZero(row.failed),
                distanceKm: numberOrZero(row.distanceKm),
                durationMinutes: numberOrZero(row.durationMinutes),
                highIncidents: numberOrZero(row.highIncidents),
                completionRate: numberOrZero(row.completionRate),
            };
        })
        .filter((driver): driver is DriverPerformance => driver !== null);
}

/** Firma una ruta privada; ausencia de ruta o error de Storage => null. */
async function signedPath(deps: DashboardDeps, path: string | null): Promise<string | null> {
    if (path === null || path.length === 0) {
        return null;
    }
    try {
        const url = await deps.signedUrl(path);
        return typeof url === "string" && url.length > 0 ? url : null;
    } catch {
        return null;
    }
}

type RpcResponse = { ok: true; data: unknown } | { ok: false; response: Response };

async function callRpc(
    deps: DashboardDeps,
    name: string,
    args: Record<string, unknown>,
): Promise<RpcResponse> {
    let result: RpcResult;
    try {
        result = await deps.rpc(name, args);
    } catch (error) {
        console.error("dashboard: fallo al llamar al RPC", name, error);
        return {
            ok: false,
            response: errorResponse(500, "internal_error", "No se pudo consultar el dashboard."),
        };
    }
    if (result.error !== null) {
        if (result.error.message.startsWith("PERMISO_DENEGADO")) {
            return {
                ok: false,
                response: errorResponse(
                    403,
                    "forbidden",
                    "Rol no autorizado para esta operacion.",
                ),
            };
        }
        console.error("dashboard: error del RPC", name, result.error.message);
        return {
            ok: false,
            response: errorResponse(500, "internal_error", "No se pudo consultar el dashboard."),
        };
    }
    return { ok: true, data: result.data };
}

interface Range {
    from: string | null;
    to: string | null;
}

function parseRange(body: Record<string, unknown>, required: boolean): Range | Response {
    const rawFrom = body["from"];
    const rawTo = body["to"];
    if (required && (rawFrom === undefined || rawTo === undefined)) {
        return errorResponse(422, "invalid_range", "from y to son obligatorios.");
    }
    const from = rawFrom === undefined ? null : parseDate(rawFrom);
    const to = rawTo === undefined ? null : parseDate(rawTo);
    if ((rawFrom !== undefined && from === null) || (rawTo !== undefined && to === null)) {
        return errorResponse(422, "invalid_range", "from y to deben ser fechas ISO 8601.");
    }
    if (from !== null && to !== null && Date.parse(from) > Date.parse(to)) {
        return errorResponse(422, "invalid_range", "from no puede ser posterior a to.");
    }
    return { from, to };
}

function isResponse(value: Range | Response): value is Response {
    return value instanceof Response;
}

export function createDashboardHandler(deps: DashboardDeps) {
    const cors = createCorsPolicy(deps.cors);

    const responder = async function responder(request: Request): Promise<Response> {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "insecure_request", "Solo se aceptan peticiones HTTPS.");
        }
        if (request.method !== "POST") {
            return methodNotAllowed(["POST"]);
        }

        const permitidos: readonly Role[] = ["admin", "logistics"];
        const autorizacion = await authorizeRoles(
            request,
            deps.verifyToken,
            deps.lookupAccount,
            permitidos,
        );
        if (!autorizacion.ok) {
            return autorizacion.response;
        }
        const { uid, role } = autorizacion.context;

        const body = await readJsonObject(request);
        if (body === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }
        const rawAction = asTrimmedString(body["action"]);
        if (rawAction === null || !(ACTIONS as readonly string[]).includes(rawAction)) {
            return errorResponse(422, "invalid_action", "Accion no admitida.");
        }
        const action = rawAction as Action;

        if (action === "session") {
            const name = await deps.displayName(uid);
            if (name === null) {
                return errorResponse(403, "forbidden", "El usuario no tiene perfil en MiKarga.");
            }
            return jsonResponse(200, { uid, role, name, active: true });
        }

        if (action === "fleet") {
            const respuesta = await callRpc(deps, "b5_dashboard_fleet", { p_uid: uid });
            if (!respuesta.ok) {
                return respuesta.response;
            }
            return jsonResponse(200, parseFleet(respuesta.data));
        }

        if (action === "deliveries") {
            const rango = parseRange(body, false);
            if (isResponse(rango)) {
                return rango;
            }
            const status = asTrimmedString(body["status"]);
            if (status !== null && !DELIVERY_STATUSES.includes(status)) {
                return errorResponse(422, "invalid_status", "Estado de entrega no admitido.");
            }
            const storeId = asTrimmedString(body["storeId"]);
            if (storeId !== null && !isUuid(storeId)) {
                return errorResponse(422, "invalid_store_id", "storeId debe ser un UUID.");
            }
            const driverId = asTrimmedString(body["driverId"]);
            if (driverId !== null && driverId.length === 0) {
                return errorResponse(422, "invalid_driver_id", "driverId no puede estar vacio.");
            }
            const respuesta = await callRpc(deps, "b5_dashboard_deliveries", {
                p_uid: uid,
                p_from: rango.from,
                p_to: rango.to,
                p_status: status,
                p_store_id: storeId,
                p_driver_id: driverId,
            });
            if (!respuesta.ok) {
                return respuesta.response;
            }
            const filas = asArray(asRecord(respuesta.data)?.deliveries)
                .map(parseDeliveryRow)
                .filter((row): row is DeliveryRow => row !== null);
            const entregas = [];
            for (const fila of filas) {
                entregas.push({
                    id: fila.id,
                    status: fila.status,
                    storeName: fila.storeName,
                    driverName: fila.driverName,
                    loadId: fila.loadId,
                    routeId: fila.routeId,
                    seq: fila.seq,
                    eta: fila.eta,
                    createdAt: fila.createdAt,
                    evidenceUrl: await signedPath(deps, fila.evidencePath),
                    signatureUrl: await signedPath(deps, fila.signaturePath),
                    receivedBy: fila.receivedBy,
                });
            }
            return jsonResponse(200, { deliveries: entregas });
        }

        if (action === "deliveryDetail") {
            const id = asTrimmedString(body["id"]);
            if (id === null || !isUuid(id)) {
                return errorResponse(422, "invalid_id", "id debe ser un UUID.");
            }
            const respuesta = await callRpc(deps, "b5_dashboard_delivery_detail", {
                p_uid: uid,
                p_id: id,
            });
            if (!respuesta.ok) {
                return respuesta.response;
            }
            const detalle = parseDetail(respuesta.data);
            if (detalle === null) {
                return jsonResponse(200, { delivery: null });
            }
            return jsonResponse(200, {
                delivery: {
                    id: detalle.id,
                    status: detalle.status,
                    storeName: detalle.storeName,
                    driverName: detalle.driverName,
                    loadId: detalle.loadId,
                    routeId: detalle.routeId,
                    createdAt: detalle.createdAt,
                    receivedBy: detalle.receivedBy,
                    evidenceUrl: await signedPath(deps, detalle.evidencePath),
                    signatureUrl: await signedPath(deps, detalle.signaturePath),
                    items: detalle.items,
                    incidents: detalle.incidents,
                },
            });
        }

        if (action === "reportSummary") {
            const rango = parseRange(body, true);
            if (isResponse(rango)) {
                return rango;
            }
            const respuesta = await callRpc(deps, "b5_dashboard_report_summary", {
                p_uid: uid,
                p_from: rango.from,
                p_to: rango.to,
            });
            if (!respuesta.ok) {
                return respuesta.response;
            }
            return jsonResponse(200, { summary: parseSummary(respuesta.data) });
        }

        if (action === "reportPeriods") {
            const rango = parseRange(body, true);
            if (isResponse(rango)) {
                return rango;
            }
            const bucket = parseBucket(body["bucket"]);
            if (bucket === null) {
                return errorResponse(422, "invalid_bucket", "bucket debe ser day, week o month.");
            }
            const respuesta = await callRpc(deps, "b5_dashboard_report_periods", {
                p_uid: uid,
                p_from: rango.from,
                p_to: rango.to,
                p_bucket: bucket,
            });
            if (!respuesta.ok) {
                return respuesta.response;
            }
            return jsonResponse(200, { periods: parsePeriods(respuesta.data) });
        }

        // driverPerformance
        const rango = parseRange(body, true);
        if (isResponse(rango)) {
            return rango;
        }
        const respuesta = await callRpc(deps, "b5_dashboard_driver_performance", {
            p_uid: uid,
            p_from: rango.from,
            p_to: rango.to,
        });
        if (!respuesta.ok) {
            return respuesta.response;
        }
        return jsonResponse(200, { drivers: parseDriverPerformance(respuesta.data) });
    };

    return async function handler(request: Request): Promise<Response> {
        const preflight = corsPreflight(request, cors);
        if (preflight !== null) {
            return preflight;
        }
        return applyCors(request, await responder(request), cors);
    };
}
