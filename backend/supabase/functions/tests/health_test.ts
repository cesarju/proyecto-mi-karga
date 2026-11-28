import { assertEquals, assertMatch } from "jsr:@std/assert@1";
import { createHealthHandler } from "../health/handler.ts";

const handler = createHealthHandler({ now: () => new Date("2026-11-28T12:34:56.000Z") });

function request(method: string, url: string): Request {
    return new Request(url, { method });
}

Deno.test("health: GET responde ok con hora ISO", async () => {
    const respuesta = await handler(request("GET", "https://mikarga.test/functions/v1/health"));
    assertEquals(respuesta.status, 200);
    assertEquals(await respuesta.json(), { status: "ok", time: "2026-11-28T12:34:56.000Z" });
    assertEquals(respuesta.headers.get("Cache-Control"), "no-store");
});

Deno.test("health: HEAD responde 200 sin cuerpo", async () => {
    const respuesta = await handler(request("HEAD", "https://mikarga.test/health"));
    assertEquals(respuesta.status, 200);
    assertEquals(await respuesta.text(), "");
});

Deno.test("health: otros metodos devuelven 405 con Allow", async () => {
    for (const method of ["POST", "PUT", "DELETE"]) {
        const respuesta = await handler(request(method, "https://mikarga.test/health"));
        assertEquals(respuesta.status, 405);
        assertEquals(respuesta.headers.get("Allow"), "GET, HEAD");
        assertEquals((await respuesta.json()).error.code, "method_not_allowed");
    }
});

Deno.test("health: exige HTTPS salvo localhost", async () => {
    const insegura = await handler(request("GET", "http://mikarga.test/health"));
    assertEquals(insegura.status, 400);
    assertEquals((await insegura.json()).error.code, "insecure_request");

    const local = await handler(request("GET", "http://127.0.0.1:54321/functions/v1/health"));
    assertEquals(local.status, 200);
});

Deno.test("health: la hora es una marca ISO valida con reloj real", async () => {
    const real = createHealthHandler({ now: () => new Date("2026-11-28T00:00:00.000Z") });
    const respuesta = await real(request("GET", "https://mikarga.test/health"));
    const cuerpo = await respuesta.json() as { status: string; time: string };
    assertEquals(cuerpo.status, "ok");
    assertMatch(cuerpo.time, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/);
});
