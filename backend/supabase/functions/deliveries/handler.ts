/**
 * Edge Functions de entregas (FASE B4):
 *   POST /deliveries/sync          -> entrega idempotente con items y evidencias
 *   POST /deliveries/incidents     -> incidencia; si es grave reutiliza recalculate
 *   POST /deliveries/store-confirm -> confirmacion de recepcion de la tienda
 *   GET  /deliveries/history       -> historial con URLs firmadas
 *   GET  /deliveries/supervision   -> conductores activos, carga, parada y ETA
 *   POST /deliveries/device-token  -> registrar/actualizar/borrar token FCM
 *
 * La logica es pura; index.ts inyecta cliente Supabase, FCM y recalculo.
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
import { asTrimmedString } from "../_shared/validation.ts";
import type { Role } from "../_shared/validation.ts";

export type RpcResult = {
    data: unknown;
    error: { message: string } | null;
};

export interface DeliveryRow {
    id: string;
    status: string;
    evidence_path: string | null;
    signature_path: string | null;
    received_by: string | null;
    created_at: string;
    route_stop_id: string;
    load_id?: string | null;
    load_external_id?: string | null;
    store_id?: string | null;
    seq?: number | null;
    eta?: string | null;
}

export interface RecalculationResult {
    recalculated: boolean;
    version: number;
    reason: string | null;
    calcMs?: number;
}

export interface DeliveriesDeps {
    verifyToken: TokenVerifier;
    lookupAccount: AccountLookup;
    rpc(name: string, args: Record<string, unknown>): Promise<RpcResult>;
    history(role: Role, uid: string, loadId: string | null): Promise<DeliveryRow[]>;
    storeIdFor(uid: string): Promise<string | null>;
    driverOwnsLoad(uid: string, loadId: string): Promise<boolean>;
    signedUrl(path: string): Promise<string>;
    recalculate(input: {
        routeId: string;
        position: { lat: number; lng: number };
        highSeverityIncident: boolean;
    }): Promise<RecalculationResult>;
}

interface DeliveryItemInput {
    orderItemId: string | null;
    orderId: string | null;
    productId: string | null;
    qtyDelivered: number;
    qtyPending: number;
}

/** Convierte los items del cliente a jsonb snake_case para el RPC. */
function parseItems(valor: unknown): DeliveryItemInput[] | null {
    if (!Array.isArray(valor)) {
        return [];
    }
    const items: DeliveryItemInput[] = [];
    for (const crudo of valor) {
        if (typeof crudo !== "object" || crudo === null) {
            return null;
        }
        const fila = crudo as Record<string, unknown>;
        const qtyDelivered = fila.qtyDelivered ?? fila.qty_delivered;
        const qtyPending = fila.qtyPending ?? fila.qty_pending;
        if (typeof qtyDelivered !== "number" || typeof qtyPending !== "number") {
            return null;
        }
        items.push({
            orderItemId: asTrimmedString(fila.orderItemId ?? fila.order_item_id),
            orderId: asTrimmedString(fila.orderId ?? fila.order_id),
            productId: asTrimmedString(fila.productId ?? fila.product_id),
            qtyDelivered,
            qtyPending,
        });
    }
    return items;
}

function rpcError(result: RpcResult): string | null {
    if (result.error === null) {
        return null;
    }
    const mensaje = result.error.message;
    if (mensaje.startsWith("PERMISO_DENEGADO")) {
        return "forbidden";
    }
    if (mensaje.startsWith("NO_ENCONTRADO")) {
        return "not_found";
    }
    if (mensaje.startsWith("VALIDACION") || mensaje.startsWith("TRANSICION_INVALIDA")) {
        return "invalid_body";
    }
    return "internal_error";
}

export function createDeliveriesHandler(deps: DeliveriesDeps) {
    return async function handler(request: Request): Promise<Response> {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "insecure_request", "Solo se aceptan peticiones HTTPS.");
        }
        const url = new URL(request.url);
        const ruta = url.pathname.replace(/\/+$/, "");
        const esSync = request.method === "POST" && ruta.endsWith("/deliveries/sync");
        const esIncidencia = request.method === "POST" && ruta.endsWith("/deliveries/incidents");
        const esConfirmacion = request.method === "POST" &&
            ruta.endsWith("/deliveries/store-confirm");
        const esHistorial = request.method === "GET" && ruta.endsWith("/deliveries/history");
        const esSupervision = request.method === "GET" && ruta.endsWith("/deliveries/supervision");
        const esToken = request.method === "POST" && ruta.endsWith("/deliveries/device-token");

        if (
            !esSync && !esIncidencia && !esConfirmacion && !esHistorial &&
            !esSupervision && !esToken
        ) {
            return methodNotAllowed(["GET", "POST"]);
        }

        const permitidos: readonly Role[] = esSupervision
            ? ["logistics", "admin"]
            : esConfirmacion
            ? ["store"]
            : esHistorial
            ? ["driver", "store", "logistics", "admin"]
            : ["driver", "store"];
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

        if (esSupervision) {
            const resultado = await deps.rpc("b4_active_drivers", {});
            if (resultado.error !== null) {
                return errorResponse(500, "internal_error", resultado.error.message);
            }
            return jsonResponse(200, { drivers: resultado.data ?? [] });
        }

        if (esHistorial) {
            const loadId = asTrimmedString(url.searchParams.get("load_id"));
            if (role === "driver" && loadId === null) {
                return errorResponse(422, "invalid_load_id", "load_id es obligatorio.");
            }
            if (role === "store") {
                const storeId = await deps.storeIdFor(uid);
                if (storeId === null) {
                    return errorResponse(403, "forbidden", "La tienda no tiene perfil.");
                }
            }
            if (
                role === "driver" && loadId !== null &&
                !(await deps.driverOwnsLoad(uid, loadId))
            ) {
                return errorResponse(403, "forbidden", "La carga no pertenece al conductor.");
            }
            const filas = await deps.history(role, uid, loadId);
            const entregas = [];
            for (const fila of filas) {
                entregas.push({
                    id: fila.id,
                    status: fila.status,
                    receivedBy: fila.received_by,
                    createdAt: fila.created_at,
                    loadId: fila.load_external_id ?? fila.load_id,
                    storeId: fila.store_id,
                    seq: fila.seq,
                    eta: fila.eta,
                    evidenceUrl: fila.evidence_path === null
                        ? null
                        : await deps.signedUrl(fila.evidence_path),
                    signatureUrl: fila.signature_path === null
                        ? null
                        : await deps.signedUrl(fila.signature_path),
                });
            }
            return jsonResponse(200, { deliveries: entregas });
        }

        const cuerpo = await readJsonObject(request);
        if (cuerpo === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }

        if (esToken) {
            const token = asTrimmedString(cuerpo["token"]);
            if (token === null || token.length === 0) {
                return errorResponse(422, "invalid_token", "token es obligatorio.");
            }
            const accion = asTrimmedString(cuerpo["action"]) ?? "register";
            if (accion === "delete") {
                const resultado = await deps.rpc("b4_device_token_delete", {
                    p_token: token,
                    p_user_id: uid,
                });
                if (resultado.error !== null) {
                    return errorResponse(500, "internal_error", resultado.error.message);
                }
                return jsonResponse(200, { deleted: true });
            }
            const resultado = await deps.rpc("b4_device_token_upsert", {
                p_token: token,
                p_user_id: uid,
            });
            if (resultado.error !== null) {
                return errorResponse(500, "internal_error", resultado.error.message);
            }
            return jsonResponse(200, { registered: true });
        }

        if (esConfirmacion) {
            const orderId = asTrimmedString(cuerpo["orderId"] ?? cuerpo["order_id"]);
            const receivedBy = asTrimmedString(cuerpo["receivedBy"] ?? cuerpo["received_by"]);
            if (orderId === null || receivedBy === null) {
                return errorResponse(
                    422,
                    "invalid_body",
                    "orderId y receivedBy son obligatorios.",
                );
            }
            const storeId = await deps.storeIdFor(uid);
            if (storeId === null) {
                return errorResponse(403, "forbidden", "La tienda no tiene perfil.");
            }
            const resultado = await deps.rpc("b4_store_confirm", {
                p_order_id: orderId,
                p_received_by: receivedBy,
                p_store_id: storeId,
                p_uid: uid,
            });
            const codigo = rpcError(resultado);
            if (codigo !== null) {
                return errorResponse(
                    codigo === "internal_error" ? 500 : 403,
                    codigo,
                    resultado.error?.message ?? "No se pudo confirmar.",
                );
            }
            return jsonResponse(200, { order: resultado.data });
        }

        if (esSync) {
            const clientId = asTrimmedString(cuerpo["clientId"] ?? cuerpo["client_id"]);
            const stopId = asTrimmedString(cuerpo["stopId"] ?? cuerpo["stop_id"]);
            const status = asTrimmedString(cuerpo["status"]);
            const items = parseItems(cuerpo["items"] ?? []);
            if (
                clientId === null || !/^[0-9a-f-]{36}$/i.test(clientId) ||
                stopId === null || status === null ||
                !["completed", "partial", "failed"].includes(status) || items === null
            ) {
                return errorResponse(422, "invalid_body", "Entrega incompleta o invalida.");
            }
            const resultado = await deps.rpc("b4_apply_delivery", {
                p_driver_id: uid,
                p_client_id: clientId,
                p_stop_id: stopId,
                p_status: status,
                p_items: items.map((item) => ({
                    order_item_id: item.orderItemId,
                    order_id: item.orderId,
                    product_id: item.productId,
                    qty_delivered: item.qtyDelivered,
                    qty_pending: item.qtyPending,
                })),
                p_received_by: asTrimmedString(cuerpo["receivedBy"] ?? cuerpo["received_by"]),
                p_evidence_path: asTrimmedString(
                    cuerpo["evidencePath"] ?? cuerpo["evidence_path"],
                ),
                p_signature_path: asTrimmedString(
                    cuerpo["signaturePath"] ?? cuerpo["signature_path"],
                ),
            });
            const codigo = rpcError(resultado);
            if (codigo !== null) {
                return errorResponse(
                    codigo === "internal_error" ? 500 : 403,
                    codigo,
                    resultado.error?.message ?? "No se pudo registrar la entrega.",
                );
            }
            return jsonResponse(200, resultado.data);
        }

        // esIncidencia
        const clientId = asTrimmedString(cuerpo["clientId"] ?? cuerpo["client_id"]);
        const routeId = asTrimmedString(cuerpo["routeId"] ?? cuerpo["route_id"]);
        const type = asTrimmedString(cuerpo["type"]);
        const severity = asTrimmedString(cuerpo["severity"]);
        const description = asTrimmedString(cuerpo["description"]);
        if (
            clientId === null || !/^[0-9a-f-]{36}$/i.test(clientId) || routeId === null ||
            type === null || description === null ||
            severity === null ||
            !["low", "medium", "high", "critical"].includes(severity)
        ) {
            return errorResponse(422, "invalid_body", "Incidencia incompleta o invalida.");
        }
        const deliveryClientId = asTrimmedString(
            cuerpo["deliveryClientId"] ?? cuerpo["delivery_client_id"],
        );
        const resultado = await deps.rpc("b4_apply_incident", {
            p_driver_id: uid,
            p_client_id: clientId,
            p_route_id: routeId,
            p_type: type,
            p_severity: severity,
            p_description: description,
            p_delivery_client_id: deliveryClientId,
        });
        const codigo = rpcError(resultado);
        if (codigo !== null) {
            return errorResponse(
                codigo === "internal_error" ? 500 : 403,
                codigo,
                resultado.error?.message ?? "No se pudo registrar la incidencia.",
            );
        }

        const positionValue = cuerpo["position"];
        const lat = typeof positionValue === "object" && positionValue !== null
            ? (positionValue as Record<string, unknown>).lat
            : undefined;
        const lng = typeof positionValue === "object" && positionValue !== null
            ? (positionValue as Record<string, unknown>).lng
            : undefined;
        const grave = severity === "high" || severity === "critical";
        let recalculo: RecalculationResult | null = null;
        if (grave && typeof lat === "number" && typeof lng === "number") {
            recalculo = await deps.recalculate({
                routeId,
                position: { lat, lng },
                highSeverityIncident: true,
            });
        }
        return jsonResponse(200, { incident: resultado.data, recalculo });
    };
}
