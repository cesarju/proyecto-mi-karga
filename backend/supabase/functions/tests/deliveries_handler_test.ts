// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { createDeliveriesHandler } from "../deliveries/handler.ts";
import type { DeliveriesDeps, DeliveryRow, RpcResult } from "../deliveries/handler.ts";
import type { Role } from "../_shared/validation.ts";

const UID = "uid_driver_001";
const CLIENTE = "b4000000-0000-4000-8000-000000000001";
const PARADA = "70000000-0000-4000-8000-000000000042";

interface Estado {
    role: Role;
    uid: string;
    llamadas: Array<{ name: string; args: Record<string, unknown> }>;
    recalculos: Array<{
        routeId: string;
        position: { lat: number; lng: number };
        highSeverityIncident: boolean;
    }>;
    filas: DeliveryRow[];
    firmas: string[];
    rpcError: string | null;
}

function post(path: string, body: unknown): Request {
    return new Request(`https://mikarga.test/functions/v1/deliveries/${path}`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer token" },
        body: JSON.stringify(body),
    });
}

function get(path: string, query = ""): Request {
    return new Request(
        `https://mikarga.test/functions/v1/deliveries/${path}${query}`,
        { headers: { Authorization: "Bearer token" } },
    );
}

function crearDeps(estado: Estado): DeliveriesDeps {
    return {
        verifyToken: async (token) => (token === "token" ? { uid: estado.uid, email: null } : null),
        lookupAccount: async () => ({ role: estado.role, active: true }),
        async rpc(name, args): Promise<RpcResult> {
            estado.llamadas.push({ name, args });
            return {
                data: estado.rpcError === null ? { id: CLIENTE, duplicate: false } : null,
                error: estado.rpcError === null ? null : { message: estado.rpcError },
            };
        },
        async history(): Promise<DeliveryRow[]> {
            return estado.filas;
        },
        async storeIdFor() {
            return "10000000-0000-4000-8000-000000000001";
        },
        async driverOwnsLoad() {
            return true;
        },
        async signedUrl(path) {
            estado.firmas.push(path);
            return `https://firmas.test/${path}`;
        },
        async recalculate(input) {
            estado.recalculos.push(input);
            return { recalculated: true, version: 2, reason: "high_severity_incident" };
        },
    };
}

function estadoInicial(role: Role = "driver", uid = UID): Estado {
    return {
        role,
        uid,
        llamadas: [],
        recalculos: [],
        filas: [],
        firmas: [],
        rpcError: null,
    };
}

Deno.test("deliveries: sincroniza una entrega con su client_id y evidence_path", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("sync", {
        clientId: CLIENTE,
        stopId: PARADA,
        status: "partial",
        items: [{
            orderItemId: "70000000-0000-4000-8000-000000000021",
            qtyDelivered: 35,
            qtyPending: 5,
        }],
        evidencePath: `${UID}/${CLIENTE}/foto.jpg`,
    }));
    assertEquals(respuesta.status, 200);
    assertEquals(estado.llamadas[0]?.name, "b4_apply_delivery");
    assertEquals(estado.llamadas[0]?.args.p_driver_id, UID);
    assertEquals(estado.llamadas[0]?.args.p_client_id, CLIENTE);
    assertEquals(estado.llamadas[0]?.args.p_evidence_path, `${UID}/${CLIENTE}/foto.jpg`);
});

Deno.test("deliveries: rechaza un client_id que no es UUID", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("sync", {
        clientId: "no-uuid",
        stopId: PARADA,
        status: "completed",
        items: [],
    }));
    assertEquals(respuesta.status, 422);
    assertEquals(estado.llamadas.length, 0);
});

Deno.test("deliveries: una incidencia grave reutiliza routes/recalculate", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("incidents", {
        clientId: CLIENTE,
        routeId: "rut-demo-supervision-1",
        type: "retraso",
        severity: "high",
        description: "Bloqueo de via",
        position: { lat: -16.5, lng: -68.12 },
    }));
    assertEquals(respuesta.status, 200);
    assertEquals(estado.llamadas[0]?.name, "b4_apply_incident");
    assertEquals(estado.recalculos.length, 1);
    assertEquals(estado.recalculos[0]?.highSeverityIncident, true);
    assertEquals(estado.recalculos[0]?.position.lat, -16.5);
});

Deno.test("deliveries: una incidencia leve no recalcula", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    await handler(post("incidents", {
        clientId: CLIENTE,
        routeId: "rut-demo-supervision-1",
        type: "comentario",
        severity: "low",
        description: "Observacion",
    }));
    assertEquals(estado.recalculos.length, 0);
});

Deno.test("deliveries: la tienda confirma solo con su store_id", async () => {
    const estado = estadoInicial("store", "uid_store_001");
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("store-confirm", {
        orderId: "ped-demo-001",
        receivedBy: "Ana Perez",
    }));
    assertEquals(respuesta.status, 200);
    assertEquals(estado.llamadas[0]?.name, "b4_store_confirm");
    assertEquals(
        estado.llamadas[0]?.args.p_store_id,
        "10000000-0000-4000-8000-000000000001",
    );
});

Deno.test("deliveries: un conductor no confirma recepciones", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("store-confirm", {
        orderId: "ped-demo-001",
        receivedBy: "Ana Perez",
    }));
    assertEquals(respuesta.status, 403);
    assertEquals(estado.llamadas.length, 0);
});

Deno.test("deliveries: el historial devuelve URLs firmadas", async () => {
    const estado = estadoInicial("driver");
    estado.filas = [{
        id: "43000000-0000-4000-8000-000000000001",
        status: "partial",
        evidence_path: `${UID}/${CLIENTE}/foto.jpg`,
        signature_path: `${UID}/${CLIENTE}/firma.png`,
        received_by: "Ana",
        created_at: "2026-11-28T10:00:00Z",
        route_stop_id: PARADA,
        load_external_id: "car-demo-supervision-1",
    }];
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(get("history", "?load_id=car-demo-supervision-1"));
    assertEquals(respuesta.status, 200);
    const datos = await respuesta.json();
    assertEquals(datos.deliveries.length, 1);
    assertEquals(datos.deliveries[0].evidenceUrl, `https://firmas.test/${UID}/${CLIENTE}/foto.jpg`);
    assertEquals(estado.firmas.length, 2);
});

Deno.test("deliveries: supervision solo para logistica", async () => {
    const estado = estadoInicial("logistics", "uid_logistics_001");
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(get("supervision"));
    assertEquals(respuesta.status, 200);
    assertEquals(estado.llamadas[0]?.name, "b4_active_drivers");
});

Deno.test("deliveries: registra el token FCM con el uid autenticado", async () => {
    const estado = estadoInicial();
    const handler = createDeliveriesHandler(crearDeps(estado));
    const respuesta = await handler(post("device-token", { token: "token-full-001" }));
    assertEquals(respuesta.status, 200);
    assertEquals(estado.llamadas[0]?.name, "b4_device_token_upsert");
    assertEquals(estado.llamadas[0]?.args.p_user_id, UID);
});
