// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { createPositionsHandler } from "../positions/handler.ts";
import type { PositionRecord, PositionsDeps } from "../positions/handler.ts";

const UID = "uid_driver_001";
const ROUTE_ID = "70000000-0000-4000-8000-000000000031";
const CLIENT_ID = "50000000-0000-4000-8000-000000000001";

function request(body: unknown, token = "token-valido"): Request {
    return new Request("https://mikarga.test/functions/v1/positions", {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
        body: JSON.stringify(body),
    });
}

function deps(overrides: Partial<PositionsDeps> = {}): PositionsDeps {
    return {
        verifyToken: async (token) => (token === "token-valido" ? { uid: UID, email: null } : null),
        lookupAccount: async () => ({ role: "driver" as const, active: true }),
        findRouteOwner: async () => ({ routeId: ROUTE_ID, owner: UID }),
        insertPosition: async (posicion): Promise<PositionRecord> => ({
            id: "11111111-1111-4111-8111-111111111111",
            clientId: posicion.clientId,
            duplicate: false,
        }),
        ...overrides,
    };
}

const POSICION = {
    client_id: CLIENT_ID,
    route_id: ROUTE_ID,
    lat: -16.5,
    lng: -68.12,
    speed: 12.5,
    recorded_at: "2026-11-28T10:00:00Z",
};

Deno.test("positions: guarda una posicion valida del conductor dueno de la ruta", async () => {
    const response = await createPositionsHandler(deps())(request(POSICION));
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as { duplicate: boolean; clientId: string };
    assertEquals(cuerpo.duplicate, false);
    assertEquals(cuerpo.clientId, CLIENT_ID);
});

Deno.test("positions: reintento con el mismo client_id se reporta duplicado", async () => {
    const insertados: string[] = [];
    const handler = createPositionsHandler(
        deps({
            insertPosition: async (posicion) => {
                insertados.push(posicion.clientId);
                return {
                    id: "22222222-2222-4222-8222-222222222222",
                    clientId: posicion.clientId,
                    duplicate: insertados.length > 1,
                };
            },
        }),
    );
    await handler(request(POSICION));
    const segunda = await handler(request(POSICION));
    const cuerpo = await segunda.json() as { duplicate: boolean };
    assertEquals(cuerpo.duplicate, true);
});

Deno.test("positions: lote devuelve guardadas y duplicadas", async () => {
    const otro = { ...POSICION, client_id: "50000000-0000-4000-8000-000000000002" };
    const handler = createPositionsHandler(
        deps({
            insertPosition: async (posicion) => ({
                id: "33333333-3333-4333-8333-333333333333",
                clientId: posicion.clientId,
                duplicate: posicion.clientId !== CLIENT_ID,
            }),
        }),
    );
    const response = await handler(request({ positions: [POSICION, otro] }));
    assertEquals(response.status, 200);
    const cuerpo = await response.json() as { saved: number; duplicates: number };
    assertEquals(cuerpo.saved, 1);
    assertEquals(cuerpo.duplicates, 1);
});

Deno.test("positions: rechaza conductor que no es dueno de la ruta", async () => {
    const response = await createPositionsHandler(
        deps({ findRouteOwner: async () => ({ routeId: ROUTE_ID, owner: "otro-conductor" }) }),
    )(request(POSICION));
    assertEquals(response.status, 403);
    const cuerpo = await response.json() as { error: { code: string } };
    assertEquals(cuerpo.error.code, "forbidden");
});

Deno.test("positions: rechaza client_id que no es UUID", async () => {
    const response = await createPositionsHandler(deps())(
        request({ ...POSICION, client_id: "no-uuid" }),
    );
    assertEquals(response.status, 422);
    const cuerpo = await response.json() as { error: { code: string } };
    assertEquals(cuerpo.error.code, "invalid_position");
});

Deno.test("positions: token invalido devuelve 401", async () => {
    const response = await createPositionsHandler(deps())(request(POSICION, "malo"));
    assertEquals(response.status, 401);
});

Deno.test("positions: external_id de carga se resuelve al UUID de ruta", async () => {
    let insertado: string | null = null;
    const handler = createPositionsHandler(
        deps({
            findRouteOwner: async (identificador) =>
                identificador === "car-demo-supervision-1"
                    ? { routeId: ROUTE_ID, owner: UID }
                    : null,
            insertPosition: async (posicion) => {
                insertado = posicion.routeId;
                return {
                    id: "44444444-4444-4444-8444-444444444444",
                    clientId: posicion.clientId,
                    duplicate: false,
                };
            },
        }),
    );
    const response = await handler(
        request({ ...POSICION, route_id: "car-demo-supervision-1" }),
    );
    assertEquals(response.status, 200);
    assertEquals(insertado, ROUTE_ID);
});
