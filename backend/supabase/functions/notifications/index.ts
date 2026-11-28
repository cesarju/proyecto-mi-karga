/** Edge Function `notifications`: despacha el outbox por FCM HTTP v1. */

import { createFcmSenderFromEnv } from "../_shared/fcm.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { createNotificationsHandler, parseOutboxData } from "./handler.ts";
import type { OutboxRow } from "./handler.ts";

const client = createServiceClient();
const sender = createFcmSenderFromEnv(
    Deno.env.get("FIREBASE_SERVICE_ACCOUNT"),
    Deno.env.get("FIREBASE_PROJECT_ID"),
);

function comoTexto(valor: unknown): string | null {
    return typeof valor === "string" ? valor : null;
}

const handler = createNotificationsHandler({
    sender,
    webhookSecret: Deno.env.get("SUPABASE_WEBHOOK_SECRET") ?? "",
    async pending(limit): Promise<OutboxRow[]> {
        const { data, error } = await client.from("notification_outbox")
            .select("id,user_id,title,body,screen,entity_id,data")
            .eq("status", "pending")
            .order("created_at", { ascending: true })
            .limit(limit);
        if (error !== null) {
            throw new Error(error.message);
        }
        return (data ?? []).map((crudo): OutboxRow => {
            const fila = (typeof crudo === "object" && crudo !== null ? crudo : {}) as Record<
                string,
                unknown
            >;
            return {
                id: comoTexto(fila.id) ?? "",
                user_id: comoTexto(fila.user_id),
                title: comoTexto(fila.title) ?? "Notificacion MiKarga",
                body: comoTexto(fila.body) ?? "",
                screen: comoTexto(fila.screen) ?? "CARGA",
                entity_id: comoTexto(fila.entity_id),
                data: parseOutboxData(fila.data),
            };
        });
    },
    async tokensFor(userId): Promise<string[]> {
        const { data } = await client.from("device_tokens")
            .select("fcm_token")
            .eq("user_id", userId);
        return (data ?? [])
            .map((fila) => {
                const registro = (typeof fila === "object" && fila !== null ? fila : {}) as Record<
                    string,
                    unknown
                >;
                return comoTexto(registro.fcm_token);
            })
            .filter((token): token is string => token !== null && token.length > 0);
    },
    async mark(id, status, error): Promise<void> {
        const { error: fallo } = await client.from("notification_outbox")
            .update({
                status,
                error: error ?? null,
                sent_at: status === "sent" ? new Date().toISOString() : null,
            })
            .eq("id", id)
            .eq("status", "pending");
        if (fallo !== null) {
            throw new Error(fallo.message);
        }
    },
});

Deno.serve(handler);
