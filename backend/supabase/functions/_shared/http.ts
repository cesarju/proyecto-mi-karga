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

/** Origenes del dashboard desarrollo; produccion se configura por variable. */
export const DEFAULT_CORS_ALLOWED_ORIGINS: readonly string[] = [
    "http://localhost:5173",
    "http://127.0.0.1:5173",
];

const DEFAULT_CORS_ALLOWED_METHODS: readonly string[] = ["POST", "OPTIONS"];
const DEFAULT_CORS_ALLOWED_HEADERS: readonly string[] = [
    "apikey",
    "authorization",
    "content-type",
    "x-client-info",
    "x-region",
    "x-supabase-api-version",
];

export interface CorsOptions {
    allowedOrigins?: readonly string[];
    allowedMethods?: readonly string[];
    allowedHeaders?: readonly string[];
}

export interface CorsPolicy {
    allowedOrigins: readonly string[];
    allowedMethods: readonly string[];
    allowedHeaders: readonly string[];
}

/** Construye la politica CORS con valores por defecto seguros. */
export function createCorsPolicy(options: CorsOptions = {}): CorsPolicy {
    return {
        allowedOrigins: options.allowedOrigins ?? DEFAULT_CORS_ALLOWED_ORIGINS,
        allowedMethods: options.allowedMethods ?? DEFAULT_CORS_ALLOWED_METHODS,
        allowedHeaders: options.allowedHeaders ?? DEFAULT_CORS_ALLOWED_HEADERS,
    };
}

function cleanOrigin(value: string | null): string | null {
    if (value === null) {
        return null;
    }
    const origin = value.trim().replace(/\/+$/, "");
    return origin.length > 0 ? origin : null;
}

/** Convierte una lista de orígenes separada por comas en un allowlist. */
export function parseAllowedOrigins(value: string | null | undefined): readonly string[] {
    const origen = (value ?? "")
        .split(",")
        .map((parte) => cleanOrigin(parte))
        .filter((parte): parte is string => parte !== null);
    return origen.length > 0 ? origen : DEFAULT_CORS_ALLOWED_ORIGINS;
}

/** Devuelve el origen solicitado solo si esta en el allowlist. */
export function corsAllowedOrigin(request: Request, policy: CorsPolicy): string | null {
    const origin = cleanOrigin(request.headers.get("origin"));
    if (origin === null || !policy.allowedOrigins.includes(origin)) {
        return null;
    }
    return origin;
}

function addVary(existing: string | null, value: string): string {
    if (existing === null || existing.trim().length === 0) {
        return value;
    }
    const valores = existing
        .split(",")
        .map((parte) => parte.trim().toLowerCase())
        .filter((parte) => parte.length > 0 && parte !== "*");
    if (!valores.includes(value.toLowerCase())) {
        valores.push(value);
    }
    return valores.join(", ");
}

/** Anade cabeceras CORS a una respuesta; no habilita orígenes arbitrarios. */
export function applyCors(request: Request, response: Response, policy: CorsPolicy): Response {
    const headers = new Headers(response.headers);
    headers.set("Vary", addVary(headers.get("vary"), "Origin"));
    const origin = corsAllowedOrigin(request, policy);
    if (origin !== null) {
        headers.set("Access-Control-Allow-Origin", origin);
    }
    return new Response(response.body, {
        status: response.status,
        statusText: response.statusText,
        headers,
    });
}

/** Responde la preflight OPTIONS o devuelve null si no es preflight. */
export function corsPreflight(request: Request, policy: CorsPolicy): Response | null {
    if (request.method !== "OPTIONS") {
        return null;
    }
    const origin = corsAllowedOrigin(request, policy);
    if (origin === null) {
        return applyCors(
            request,
            errorResponse(403, "origin_not_allowed", "Origen no permitido."),
            policy,
        );
    }
    return new Response(null, {
        status: 204,
        headers: {
            "Access-Control-Allow-Origin": origin,
            "Access-Control-Allow-Methods": policy.allowedMethods.join(", "),
            "Access-Control-Allow-Headers": policy.allowedHeaders.join(", "),
            "Access-Control-Max-Age": "86400",
            "Vary": "Origin",
        },
    });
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
