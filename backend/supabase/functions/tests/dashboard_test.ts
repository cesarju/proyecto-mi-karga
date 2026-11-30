// deno-lint-ignore-file require-await
import { assertEquals } from "jsr:@std/assert@1";
import { createDashboardHandler } from "../dashboard/handler.ts";
import type { DashboardDeps, RpcResult } from "../dashboard/handler.ts";
import type { Role } from "../_shared/validation.ts";

const UID = "uid_admin_001";
const ENTREGA = "a1000000-0000-4000-8000-000000000001";
const PARADA = "70000000-0000-4000-8000-000000000043";
const TIENDA = "10000000-0000-4000-8000-000000000001";

interface Llamada {
    name: string;
    args: Record<string, unknown>;
}

interface Estado {
    role: Role;
    active: boolean;
    uid: string;
    name: string | null;
    perfil: boolean;
    rpcError: string | null;
    signFails: boolean;
    llamadas: Llamada[];
    firmas: string[];
}

function estadoInicial(role: Role = "admin"): Estado {
    return {
        role,
        active: true,
        uid: UID,
        name: "Administrador MiKarga",
        perfil: true,
        rpcError: null,
        signFails: false,
        llamadas: [],
        firmas: [],
    };
}

function datosRpc(name: string): unknown {
    switch (name) {
        case "b5_dashboard_fleet":
            return {
                drivers: [{
                    driverId: "uid_driver_001",
                    driverName: "Juan Quispe",
                    vehicleId: "30000000-0000-4000-8000-000000000001",
                    plate: "1234-ABC",
                    loadId: "car-demo-supervision-1",
                    routeId: "rut-demo-supervision-1",
                    version: 3,
                    lat: -16.51,
                    lng: -68.13,
                    speed: 32,
                    recordedAt: "2026-11-20T10:02:00.000Z",
                    nextStopId: PARADA,
                    nextStoreName: "Tienda San Pedro",
                    eta: "2026-11-20T10:30:00.000Z",
                }],
                totals: { active: 1, available: 2, outOfService: 0 },
            };
        case "b5_dashboard_deliveries":
            return {
                deliveries: [{
                    id: ENTREGA,
                    status: "partial",
                    storeName: "Tienda Sopocachi",
                    driverName: "Juan Quispe",
                    loadId: "car-demo-supervision-1",
                    routeId: "rut-demo-supervision-1",
                    seq: 2,
                    eta: "2026-11-20T10:06:00.000Z",
                    createdAt: "2026-11-20T10:05:00.000Z",
                    evidencePath: "uid_driver_001/ent-001/foto.jpg",
                    signaturePath: "uid_driver_001/ent-001/firma.png",
                    receivedBy: "Ana Perez",
                }],
            };
        case "b5_dashboard_delivery_detail":
            return {
                delivery: {
                    id: ENTREGA,
                    status: "completed",
                    storeName: "Tienda Sopocachi",
                    driverName: "Juan Quispe",
                    loadId: "car-demo-supervision-1",
                    routeId: "rut-demo-supervision-1",
                    createdAt: "2026-11-20T10:05:00.000Z",
                    receivedBy: "Ana Perez",
                    evidencePath: "uid_driver_001/ent-001/foto.jpg",
                    signaturePath: null,
                    items: [{ productName: "Leche Entera 1 L", qtyDelivered: 35, qtyPending: 5 }],
                    incidents: [{
                        type: "retraso",
                        severity: "high",
                        description: "Bloqueo de via",
                        createdAt: "2026-11-20T10:06:00.000Z",
                    }],
                },
            };
        case "b5_dashboard_report_summary":
            return {
                summary: {
                    total: 9,
                    completed: 1,
                    pending: 7,
                    partial: 1,
                    failed: 0,
                    distanceKm: 12,
                    durationMinutes: 40,
                    onTime: 1,
                    late: 1,
                },
            };
        case "b5_dashboard_report_periods":
            return {
                periods: [{
                    period: "2026-11-20",
                    total: 9,
                    completed: 1,
                    pending: 7,
                    partial: 1,
                    failed: 0,
                    distanceKm: 12,
                    durationMinutes: 40,
                }],
            };
        case "b5_dashboard_driver_performance":
            return {
                drivers: [{
                    driverId: "uid_driver_001",
                    driverName: "Juan Quispe",
                    total: 3,
                    completed: 1,
                    partial: 0,
                    failed: 0,
                    distanceKm: 5,
                    durationMinutes: 20,
                    highIncidents: 1,
                    completionRate: 0.3333,
                }],
            };
        default:
            return null;
    }
}

function crearDeps(estado: Estado): DashboardDeps {
    return {
        verifyToken: (token) =>
            Promise.resolve(token === "token-ok" ? { uid: estado.uid, email: null } : null),
        lookupAccount: () =>
            Promise.resolve(
                estado.perfil ? { role: estado.role, active: estado.active } : null,
            ),
        displayName: () => Promise.resolve(estado.name),
        async rpc(name, args): Promise<RpcResult> {
            estado.llamadas.push({ name, args });
            return {
                data: estado.rpcError === null ? datosRpc(name) : null,
                error: estado.rpcError === null ? null : { message: estado.rpcError },
            };
        },
        async signedUrl(path): Promise<string> {
            estado.firmas.push(path);
            if (estado.signFails) {
                throw new Error("storage indisponible");
            }
            return `https://firmas.test/${path}`;
        },
    };
}

function post(body: unknown, token: string | null = "token-ok", url?: string): Request {
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (token !== null) {
        headers.Authorization = `Bearer ${token}`;
    }
    return new Request(url ?? "https://mikarga.test/functions/v1/dashboard", {
        method: "POST",
        headers,
        body: JSON.stringify(body),
    });
}

Deno.test("dashboard: session devuelve el perfil activo de admin", async () => {
    const estado = estadoInicial();
    const respuesta = await createDashboardHandler(crearDeps(estado))(post({ action: "session" }));
    assertEquals(respuesta.status, 200);
    assertEquals(await respuesta.json(), {
        uid: UID,
        role: "admin",
        name: "Administrador MiKarga",
        active: true,
    });
    assertEquals(estado.llamadas.length, 0);
});

Deno.test("dashboard: session admite logistica", async () => {
    const estado = estadoInicial("logistics");
    estado.name = "Logistica PIL Andina";
    const respuesta = await createDashboardHandler(crearDeps(estado))(post({ action: "session" }));
    assertEquals(respuesta.status, 200);
    assertEquals((await respuesta.json()).role, "logistics");
});

Deno.test("dashboard: session rechaza conductor, inactivo y sin perfil", async () => {
    const conductor = estadoInicial("driver");
    assertEquals(
        (await createDashboardHandler(crearDeps(conductor))(post({ action: "session" }))).status,
        403,
    );

    const inactivo = estadoInicial();
    inactivo.active = false;
    const respuestaInactiva = await createDashboardHandler(crearDeps(inactivo))(
        post({ action: "session" }),
    );
    assertEquals(respuestaInactiva.status, 403);
    assertEquals((await respuestaInactiva.json()).error.code, "inactive_user");

    const sinPerfil = estadoInicial();
    sinPerfil.perfil = false;
    assertEquals(
        (await createDashboardHandler(crearDeps(sinPerfil))(post({ action: "session" }))).status,
        403,
    );

    const sinNombre = estadoInicial();
    sinNombre.name = null;
    assertEquals(
        (await createDashboardHandler(crearDeps(sinNombre))(post({ action: "session" }))).status,
        403,
    );
});

Deno.test("dashboard: exige token valido", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    const sinToken = await handler(post({ action: "session" }, null));
    assertEquals(sinToken.status, 401);
    assertEquals((await sinToken.json()).error.code, "unauthorized");
    const invalido = await handler(post({ action: "session" }, "token-malo"));
    assertEquals(invalido.status, 401);
    assertEquals((await invalido.json()).error.code, "invalid_token");
    assertEquals(estado.llamadas.length, 0);
});

Deno.test("dashboard: action fleet pasa el uid verificado al RPC", async () => {
    const estado = estadoInicial("logistics");
    estado.uid = "uid_logistics_001";
    const respuesta = await createDashboardHandler(crearDeps(estado))(post({ action: "fleet" }));
    assertEquals(respuesta.status, 200);
    const datos = await respuesta.json();
    assertEquals(datos.drivers[0].plate, "1234-ABC");
    assertEquals(datos.totals, { active: 1, available: 2, outOfService: 0 });
    assertEquals(estado.llamadas[0]?.name, "b5_dashboard_fleet");
    assertEquals(estado.llamadas[0]?.args.p_uid, "uid_logistics_001");
});

Deno.test("dashboard: action deliveries filtra, firma evidencias y tolera fallos", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    const respuesta = await handler(post({
        action: "deliveries",
        from: "2026-11-20",
        to: "2026-11-21T00:00:00Z",
        status: "partial",
        storeId: TIENDA,
        driverId: "uid_driver_001",
    }));
    assertEquals(respuesta.status, 200);
    const datos = await respuesta.json();
    assertEquals(datos.deliveries.length, 1);
    assertEquals(
        datos.deliveries[0].evidenceUrl,
        `https://firmas.test/uid_driver_001/ent-001/foto.jpg`,
    );
    assertEquals(
        datos.deliveries[0].signatureUrl,
        `https://firmas.test/uid_driver_001/ent-001/firma.png`,
    );
    assertEquals(estado.firmas.length, 2);
    const args = estado.llamadas[0]?.args;
    assertEquals(args?.p_from, "2026-11-20T00:00:00.000Z");
    assertEquals(args?.p_status, "partial");
    assertEquals(args?.p_store_id, TIENDA);
    assertEquals(args?.p_driver_id, "uid_driver_001");

    estado.signFails = true;
    const conFallo = await handler(post({ action: "deliveries" }));
    assertEquals(conFallo.status, 200);
    assertEquals((await conFallo.json()).deliveries[0].evidenceUrl, null);
});

Deno.test("dashboard: valida fechas, estados, ids y storeId", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    const casos: unknown[] = [
        { action: "deliveries", status: "entregado" },
        { action: "deliveries", from: "no-fecha" },
        { action: "deliveries", from: "2026-11-22", to: "2026-11-20" },
        { action: "deliveries", storeId: "no-uuid" },
        { action: "deliveryDetail", id: "no-uuid" },
        { action: "reportSummary", from: "2026-11-20" },
        { action: "reportPeriods", from: "2026-11-20", to: "2026-11-21", bucket: "year" },
        { action: "desconocida" },
    ];
    for (const cuerpo of casos) {
        const respuesta = await handler(post(cuerpo));
        assertEquals(respuesta.status, 422);
        assertEquals(typeof (await respuesta.json()).error.code, "string");
    }
    assertEquals(estado.llamadas.length, 0);
});

Deno.test("dashboard: deliveryDetail devuelve items, incidencias y URLs", async () => {
    const estado = estadoInicial();
    const respuesta = await createDashboardHandler(crearDeps(estado))(
        post({ action: "deliveryDetail", id: ENTREGA }),
    );
    assertEquals(respuesta.status, 200);
    const datos = await respuesta.json();
    assertEquals(datos.delivery.status, "completed");
    assertEquals(datos.delivery.items[0].qtyDelivered, 35);
    assertEquals(datos.delivery.incidents[0].severity, "high");
    assertEquals(
        datos.delivery.evidenceUrl,
        `https://firmas.test/uid_driver_001/ent-001/foto.jpg`,
    );
    assertEquals(datos.delivery.signatureUrl, null);
    assertEquals(estado.llamadas[0]?.args.p_id, ENTREGA);
});

Deno.test("dashboard: deliveryDetail sin entrega devuelve null", async () => {
    const estado = estadoInicial();
    estado.llamadas.push({ name: "inicial", args: {} });
    const handler = createDashboardHandler({
        ...crearDeps(estado),
        async rpc(): Promise<RpcResult> {
            return { data: { delivery: null }, error: null };
        },
    });
    const respuesta = await handler(post({ action: "deliveryDetail", id: PARADA }));
    assertEquals(respuesta.status, 200);
    assertEquals(await respuesta.json(), { delivery: null });
});

Deno.test("dashboard: reportSummary y reportPeriods exigen rango", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    const resumen = await handler(post({
        action: "reportSummary",
        from: "2026-11-20T00:00:00Z",
        to: "2026-11-21T00:00:00Z",
    }));
    assertEquals(resumen.status, 200);
    assertEquals((await resumen.json()).summary.total, 9);

    const periodos = await handler(post({
        action: "reportPeriods",
        from: "2026-11-20",
        to: "2026-11-30",
        bucket: "month",
    }));
    assertEquals(periodos.status, 200);
    assertEquals((await periodos.json()).periods[0].period, "2026-11-20");
    assertEquals(estado.llamadas[1]?.args.p_bucket, "month");
});

Deno.test("dashboard: driverPerformance devuelve la lista del RPC", async () => {
    const estado = estadoInicial();
    const respuesta = await createDashboardHandler(crearDeps(estado))(post({
        action: "driverPerformance",
        from: "2026-11-20",
        to: "2026-11-30",
    }));
    assertEquals(respuesta.status, 200);
    assertEquals((await respuesta.json()).drivers[0].completionRate, 0.3333);
});

Deno.test("dashboard: mapea errores del RPC al sobre de error", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    estado.rpcError = "fallo de base de datos";
    const errorInterno = await handler(post({ action: "fleet" }));
    assertEquals(errorInterno.status, 500);
    assertEquals((await errorInterno.json()).error.code, "internal_error");

    estado.rpcError = "PERMISO_DENEGADO: perfil inactivo";
    const prohibido = await handler(post({ action: "fleet" }));
    assertEquals(prohibido.status, 403);
    assertEquals((await prohibido.json()).error.code, "forbidden");
});

Deno.test("dashboard: rechaza metodo distinto de POST y HTTP inseguro", async () => {
    const estado = estadoInicial();
    const handler = createDashboardHandler(crearDeps(estado));
    const get = new Request("https://mikarga.test/functions/v1/dashboard", {
        method: "GET",
        headers: { Authorization: "Bearer token-ok" },
    });
    const respuestaGet = await handler(get);
    assertEquals(respuestaGet.status, 405);
    assertEquals(respuestaGet.headers.get("Allow"), "POST");

    const insegura = post(
        { action: "session" },
        "token-ok",
        "http://mikarga.test/functions/v1/dashboard",
    );
    const respuestaInsegura = await handler(insegura);
    assertEquals(respuestaInsegura.status, 400);
    assertEquals((await respuestaInsegura.json()).error.code, "insecure_request");
});

function preflight(origin: string): Request {
    return new Request("https://mikarga.test/functions/v1/dashboard", {
        method: "OPTIONS",
        headers: {
            Origin: origin,
            "Access-Control-Request-Method": "POST",
            "Access-Control-Request-Headers": "authorization,content-type,apikey",
        },
    });
}

Deno.test("dashboard: responde preflight CORS para el dashboard local", async () => {
    const handler = createDashboardHandler(crearDeps(estadoInicial()));
    const respuesta = await handler(preflight("http://127.0.0.1:5173"));
    assertEquals(respuesta.status, 204);
    assertEquals(respuesta.headers.get("Access-Control-Allow-Origin"), "http://127.0.0.1:5173");
    assertEquals(respuesta.headers.get("Access-Control-Allow-Methods"), "POST, OPTIONS");
    assertEquals(
        respuesta.headers.get("Access-Control-Allow-Headers")?.includes("authorization"),
        true,
    );
});

Deno.test("dashboard: rechaza preflight de origen no permitido", async () => {
    const handler = createDashboardHandler(crearDeps(estadoInicial()));
    const respuesta = await handler(preflight("https://origen-malicioso.test"));
    assertEquals(respuesta.status, 403);
    assertEquals(respuesta.headers.get("Access-Control-Allow-Origin"), null);
    assertEquals((await respuesta.json()).error.code, "origin_not_allowed");
});

Deno.test("dashboard: agrega CORS a respuestas JSON del origen permitido", async () => {
    const handler = createDashboardHandler(crearDeps(estadoInicial()));
    const request = new Request("https://mikarga.test/functions/v1/dashboard", {
        method: "POST",
        headers: {
            Authorization: "Bearer token-ok",
            "Content-Type": "application/json",
            Origin: "http://localhost:5173",
        },
        body: JSON.stringify({ action: "session" }),
    });
    const respuesta = await handler(request);
    assertEquals(respuesta.status, 200);
    assertEquals(respuesta.headers.get("Access-Control-Allow-Origin"), "http://localhost:5173");
    assertEquals(respuesta.headers.get("Vary"), "Origin");
});

Deno.test("dashboard: usa el allowlist configurado por despliegue", async () => {
    const handler = createDashboardHandler({
        ...crearDeps(estadoInicial()),
        cors: { allowedOrigins: ["https://dashboard.mikarga.bo"] },
    });
    const permitido = await handler(preflight("https://dashboard.mikarga.bo"));
    assertEquals(permitido.status, 204);
    const rechazado = await handler(preflight("http://localhost:5173"));
    assertEquals(rechazado.status, 403);
});
