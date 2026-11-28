/**
 * Envio de notificaciones push por Firebase Cloud Messaging HTTP v1.
 * La autenticacion reutiliza el proveedor OAuth de cuenta de servicio de
 * firebase_admin.ts; el scope es distinto (`firebase.messaging`).
 */

import { createGoogleAccessTokenProvider } from "./firebase_admin.ts";

const FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

export interface FcmMessage {
    token: string;
    title: string;
    body: string;
    screen: string;
    entityId?: string | null;
    data?: Record<string, string>;
}

export interface FcmSender {
    send(message: FcmMessage): Promise<void>;
}

export function createFcmSenderFromEnv(
    serviceAccountRaw: string | undefined,
    projectIdOverride?: string,
): FcmSender | null {
    const serviceAccount = parseProject(serviceAccountRaw, projectIdOverride);
    const accessToken = createGoogleAccessTokenProvider(FCM_SCOPE, serviceAccountRaw);
    if (serviceAccount === null || accessToken === null) {
        return null;
    }
    const endpoint = `https://fcm.googleapis.com/v1/projects/${serviceAccount}/messages:send`;

    return {
        async send(message: FcmMessage): Promise<void> {
            const token = await accessToken();
            const data: Record<string, string> = {
                kind: message.data?.kind ?? "notification",
                screen: message.screen,
                ...message.data,
            };
            if (message.entityId !== null && message.entityId !== undefined) {
                data.entityId = message.entityId;
            }
            const response = await fetch(endpoint, {
                method: "POST",
                headers: {
                    "Authorization": `Bearer ${token}`,
                    "Content-Type": "application/json",
                },
                body: JSON.stringify({
                    message: {
                        token: message.token,
                        notification: { title: message.title, body: message.body },
                        data,
                        android: { priority: "high" },
                    },
                }),
            });
            if (!response.ok) {
                const detail = await response.text();
                throw new Error(`FCM ${response.status}: ${detail.slice(0, 200)}`);
            }
        },
    };
}

function parseProject(
    serviceAccountRaw: string | undefined,
    projectIdOverride?: string,
): string | null {
    if ((projectIdOverride ?? "").trim().length > 0) {
        return projectIdOverride!.trim();
    }
    if (serviceAccountRaw === undefined || serviceAccountRaw.trim().length === 0) {
        return null;
    }
    try {
        const parsed: unknown = JSON.parse(serviceAccountRaw);
        if (typeof parsed !== "object" || parsed === null) {
            return null;
        }
        const project = (parsed as Record<string, unknown>).project_id;
        return typeof project === "string" && project.length > 0 ? project : null;
    } catch {
        return null;
    }
}
