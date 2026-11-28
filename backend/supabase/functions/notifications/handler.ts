/**
 * Edge Function `notifications`.
 *
 * Un database webhook de Supabase (INSERT en public.notification_outbox) llama
 * a esta funcion. Se eligio webhook en lugar de pg_net porque no requiere
 * extensiones en la base y mantiene el envio FCM fuera de la transaccion SQL.
 */

import type { FcmSender } from "../_shared/fcm.ts";
import { errorResponse, isSecureRequest, jsonResponse, methodNotAllowed } from "../_shared/http.ts";

export interface OutboxRow {
    id: string;
    user_id: string | null;
    title: string;
    body: string;
    screen: string;
    entity_id: string | null;
    data: Record<string, string>;
}

export interface NotificationsDeps {
    sender: FcmSender | null;
    webhookSecret: string;
    pending(limit: number): Promise<OutboxRow[]>;
    tokensFor(userId: string): Promise<string[]>;
    mark(id: string, status: "sent" | "failed", error?: string): Promise<void>;
}

function texto(value: unknown): string | null {
    return typeof value === "string" ? value : null;
}

export function createNotificationsHandler(deps: NotificationsDeps) {
    return async function handler(request: Request): Promise<Response> {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "insecure_request", "Solo se aceptan peticiones HTTPS.");
        }
        if (request.method !== "POST") {
            return methodNotAllowed(["POST"]);
        }
        const secreto = request.headers.get("x-mikarga-webhook-secret") ?? "";
        if (secreto.length === 0 || secreto !== deps.webhookSecret) {
            return errorResponse(401, "unauthorized", "Webhook no autorizado.");
        }
        if (deps.sender === null) {
            return errorResponse(503, "firebase_not_configured", "FCM no esta configurado.");
        }

        const filas = await deps.pending(30);
        let enviados = 0;
        let fallidos = 0;
        for (const fila of filas) {
            if (fila.user_id === null) {
                await deps.mark(fila.id, "sent");
                continue;
            }
            const tokens = await deps.tokensFor(fila.user_id);
            if (tokens.length === 0) {
                await deps.mark(fila.id, "sent");
                continue;
            }
            let error: string | null = null;
            for (const token of tokens) {
                try {
                    await deps.sender.send({
                        token,
                        title: fila.title,
                        body: fila.body,
                        screen: fila.screen,
                        entityId: fila.entity_id,
                        data: fila.data,
                    });
                    enviados += 1;
                } catch (fallo) {
                    error = fallo instanceof Error ? fallo.message : "FCM rechazo el mensaje.";
                }
            }
            await deps.mark(fila.id, error === null ? "sent" : "failed", error ?? undefined);
            if (error !== null) {
                fallidos += 1;
            }
        }
        return jsonResponse(200, { processed: filas.length, sent: enviados, failed: fallidos });
    };
}

/** Parsea el bloque `data` del outbox garantizando solo strings (FCM HTTP v1). */
export function parseOutboxData(value: unknown): Record<string, string> {
    if (typeof value !== "object" || value === null || Array.isArray(value)) {
        return {};
    }
    const resultado: Record<string, string> = {};
    for (const [clave, valor] of Object.entries(value)) {
        const convertido = texto(valor);
        if (convertido !== null) {
            resultado[clave] = convertido;
        }
    }
    return resultado;
}
