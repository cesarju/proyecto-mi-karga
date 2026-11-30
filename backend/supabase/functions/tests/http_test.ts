import { assertEquals } from "jsr:@std/assert@1";
import {
    DEFAULT_CORS_ALLOWED_ORIGINS,
    isSecureRequest,
    parseAllowedOrigins,
} from "../_shared/http.ts";

Deno.test("isSecureRequest: acepta https directo", () => {
    assertEquals(isSecureRequest(new Request("https://mikarga.test/health")), true);
});

Deno.test("isSecureRequest: rechaza http externo sin cabecera de reenvio", () => {
    assertEquals(isSecureRequest(new Request("http://mikarga.test/health")), false);
});

Deno.test("isSecureRequest: acepta http en localhost para desarrollo", () => {
    assertEquals(
        isSecureRequest(new Request("http://127.0.0.1:54321/functions/v1/health")),
        true,
    );
});

Deno.test("isSecureRequest: acepta el http interno del gateway con x-forwarded-proto=https", () => {
    const request = new Request(
        "http://qumihxpcrzmssddfkyke.supabase.co/functions/v1/health",
        { headers: { "x-forwarded-proto": "https" } },
    );
    assertEquals(isSecureRequest(request), true);
});

Deno.test("isSecureRequest: acepta cadena de x-forwarded-proto que contiene https", () => {
    const request = new Request("http://mikarga.test/health", {
        headers: { "x-forwarded-proto": "http, https" },
    });
    assertEquals(isSecureRequest(request), true);
});

Deno.test("isSecureRequest: rechaza x-forwarded-proto=http explicito", () => {
    const request = new Request("http://mikarga.test/health", {
        headers: { "x-forwarded-proto": "http" },
    });
    assertEquals(isSecureRequest(request), false);
});

Deno.test("isSecureRequest: acepta el host interno de Supabase sin header", () => {
    const request = new Request(
        "http://qumihxpcrzmssddfkyke.supabase.co/functions/v1/health",
    );
    assertEquals(isSecureRequest(request), true);
});

Deno.test("parseAllowedOrigins: normaliza la lista configurada", () => {
    assertEquals(
        parseAllowedOrigins(" https://panel.test/ , http://127.0.0.1:5173 ,, "),
        ["https://panel.test", "http://127.0.0.1:5173"],
    );
});

Deno.test("parseAllowedOrigins: usa los orígenes locales si no hay configuración", () => {
    assertEquals(parseAllowedOrigins(undefined), DEFAULT_CORS_ALLOWED_ORIGINS);
    assertEquals(parseAllowedOrigins(" , "), DEFAULT_CORS_ALLOWED_ORIGINS);
});
