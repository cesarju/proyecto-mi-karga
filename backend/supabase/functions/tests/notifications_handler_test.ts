// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import type { FcmMessage, FcmSender } from "../_shared/fcm.ts";
import { createNotificationsHandler } from "../notifications/handler.ts";
import type { NotificationsDeps, OutboxRow } from "../notifications/handler.ts";

const FILA: OutboxRow = {
    id: "99000000-0000-4000-8000-000000000001",
    user_id: "uid_driver_001",
    title: "Nueva carga asignada",
    body: "Revisa tu ruta.",
    screen: "RUTA",
    entity_id: "car-demo-supervision-1",
    data: { kind: "load_assigned" },
};

interface Estado {
    mensajes: FcmMessage[];
    marcas: Array<{ id: string; status: string; error?: string }>;
    fallar: boolean;
}

function crearDeps(estado: Estado): NotificationsDeps {
    const sender: FcmSender = {
        async send(mensaje) {
            if (estado.fallar) {
                throw new Error("FCM 400: invalid token");
            }
            estado.mensajes.push(mensaje);
        },
    };
    return {
        sender,
        webhookSecret: "webhook-secreto",
        async pending() {
            return [FILA];
        },
        async tokensFor() {
            return ["token-dispositivo-1", "token-dispositivo-2"];
        },
        async mark(id, status, error) {
            estado.marcas.push({ id, status, error });
        },
    };
}

function request(secret = "webhook-secreto"): Request {
    return new Request("https://mikarga.test/functions/v1/notifications", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            "x-mikarga-webhook-secret": secret,
        },
        body: JSON.stringify({ type: "INSERT", table: "notification_outbox" }),
    });
}

function estadoInicial(): Estado {
    return { mensajes: [], marcas: [], fallar: false };
}

Deno.test("notifications: rechaza un webhook sin secreto", async () => {
    const estado = estadoInicial();
    const handler = createNotificationsHandler(crearDeps(estado));
    const respuesta = await handler(request("incorrecto"));
    assertEquals(respuesta.status, 401);
    assertEquals(estado.mensajes.length, 0);
});

Deno.test("notifications: envia FCM a todos los dispositivos y marca el outbox", async () => {
    const estado = estadoInicial();
    const handler = createNotificationsHandler(crearDeps(estado));
    const respuesta = await handler(request());
    assertEquals(respuesta.status, 200);
    assertEquals(estado.mensajes.length, 2);
    assertEquals(estado.mensajes[0]?.screen, "RUTA");
    assertEquals(estado.mensajes[0]?.data?.["kind"], "load_assigned");
    assertEquals(estado.mensajes[0]?.entityId, "car-demo-supervision-1");
    assertEquals(estado.marcas.length, 1);
    assertEquals(estado.marcas[0]?.status, "sent");
});

Deno.test("notifications: un rechazo FCM marca el aviso como fallido", async () => {
    const estado = estadoInicial();
    estado.fallar = true;
    const handler = createNotificationsHandler(crearDeps(estado));
    const respuesta = await handler(request());
    assertEquals(respuesta.status, 200);
    assertEquals(estado.marcas[0]?.status, "failed");
    assertEquals(estado.marcas[0]?.error?.includes("FCM 400"), true);
});

Deno.test("notifications: sin configuracion FCM responde 503", async () => {
    const deps = crearDeps(estadoInicial());
    deps.sender = null;
    const handler = createNotificationsHandler(deps);
    const respuesta = await handler(request());
    assertEquals(respuesta.status, 503);
});
