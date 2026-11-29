/**
 * Utilidades HTTP compartidas por las Edge Functions de MiKarga.
 * Todas las respuestas son JSON y no exponen detalles internos.
 */

/** Respuesta JSON con el codigo de estado indicado. */
export function jsonResponse(status: number, body: unknown): Response {
    return new Response(JSON.stringify(body), {
        status,
        headers: {
            "Content-Type": "application/json; charset=utf-8",
            "Cache-Control": "no-store",
        },
    });
}

/** Error uniforme: { error: { code, message } }. */
export function errorResponse(status: number, code: string, message: string): Response {
    return jsonResponse(status, { error: { code, message } });
}

/** Respuesta 405 con la cabecera Allow. */
export function methodNotAllowed(allowed: readonly string[]): Response {
    const response = errorResponse(405, "method_not_allowed", "Metodo no permitido.");
    response.headers.set("Allow", allowed.join(", "));
    return response;
}

/**
 * Solo se acepta HTTPS. Se permite HTTP en localhost para desarrollo local
 * con `supabase functions serve`.
 */
export function isSecureRequest(request: Request): boolean {
    const url = new URL(request.url);
    if (url.protocol === "https:") {
        return true;
    }
    const host = url.hostname.toLowerCase();
    if (host === "localhost" || host === "127.0.0.1" || host === "::1" || host === "[::1]") {
        return true;
    }
    // El gateway de Supabase termina TLS y reenvia la peticion a Deno con
    // request.url = http://. El protocolo externo real viaja en
    // x-forwarded-proto (https cuando el cliente entro por HTTPS).
    const forwarded = request.headers.get("x-forwarded-proto");
    if (forwarded !== null) {
        const esHttps = forwarded
            .split(",")
            .some((valor) => valor.trim().toLowerCase() === "https");
        if (esHttps) {
            return true;
        }
    }
    // Respaldo: el gateway solo expone HTTPS hacia afuera, por lo que una
    // peticion interna http:// a un host de Supabase ya paso por TLS.
    return host.endsWith(".supabase.co");
}

/** Extrae el token de `Authorization: Bearer <token>`. */
export function bearerToken(request: Request): string | null {
    const header = request.headers.get("authorization");
    if (header === null) {
        return null;
    }
    const match = /^Bearer\s+(.+)$/i.exec(header.trim());
    if (match === null) {
        return null;
    }
    const token = (match[1] ?? "").trim();
    return token.length > 0 ? token : null;
}

/** Lee un cuerpo JSON que debe ser un objeto; devuelve null si no lo es. */
export async function readJsonObject(request: Request): Promise<Record<string, unknown> | null> {
    let body: unknown;
    try {
        body = await request.json();
    } catch {
        return null;
    }
    if (typeof body !== "object" || body === null || Array.isArray(body)) {
        return null;
    }
    return body as Record<string, unknown>;
}
