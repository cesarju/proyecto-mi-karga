import { assertEquals } from "jsr:@std/assert@1";
import { createResolveUsernameHandler } from "../resolve-username/handler.ts";

const EMAIL = "juan.quispe@mikarga.bo";

function post(body: unknown, headers: Record<string, string> = {}): Request {
    return new Request("https://mikarga.test/functions/v1/resolve-username", {
        method: "POST",
        headers: { "Content-Type": "application/json", ...headers },
        body: JSON.stringify(body),
    });
}

function handlerWith(email: string | null) {
    return createResolveUsernameHandler({
        lookupEmailByUsername: () => Promise.resolve(email),
    });
}

Deno.test("resolve-username: devuelve el correo sin token (funcion publica)", async () => {
    const response = await handlerWith(EMAIL)(post({ username: "jquispe" }));
    assertEquals(response.status, 200);
    const body = await response.json() as { email: string };
    assertEquals(body.email, EMAIL);
});

Deno.test("resolve-username: normaliza el usuario a minusculas", async () => {
    let received = "";
    const handler = createResolveUsernameHandler({
        lookupEmailByUsername: (username) => {
            received = username;
            return Promise.resolve(EMAIL);
        },
    });
    const response = await handler(post({ username: "  JQuispe  " }));
    assertEquals(response.status, 200);
    assertEquals(received, "jquispe");
});

Deno.test("resolve-username: usuario inexistente devuelve 404 generico", async () => {
    const response = await handlerWith(null)(post({ username: "nadie" }));
    assertEquals(response.status, 404);
    const body = await response.json() as { error: { code: string; message: string } };
    assertEquals(body.error.code, "not_found");
    assertEquals(body.error.message.includes("nadie"), false);
});

Deno.test("resolve-username: usuario invalido devuelve 422", async () => {
    const response = await handlerWith(EMAIL)(post({ username: "a" }));
    assertEquals(response.status, 422);
});

Deno.test("resolve-username: cuerpo invalido devuelve 400", async () => {
    const request = new Request("https://mikarga.test/functions/v1/resolve-username", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: "no-es-json",
    });
    const response = await handlerWith(EMAIL)(request);
    assertEquals(response.status, 400);
});

Deno.test("resolve-username: solo acepta POST", async () => {
    const request = new Request("https://mikarga.test/functions/v1/resolve-username", {
        method: "GET",
    });
    const response = await handlerWith(EMAIL)(request);
    assertEquals(response.status, 405);
});

Deno.test("resolve-username: rechaza HTTP fuera de localhost", async () => {
    const request = new Request("http://mikarga.test/functions/v1/resolve-username", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username: "jquispe" }),
    });
    const response = await handlerWith(EMAIL)(request);
    assertEquals(response.status, 400);
});
