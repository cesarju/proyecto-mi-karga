/** Endpoint de salud sin autenticacion: solo HTTPS y respuesta uniforme. */

import { errorResponse, isSecureRequest, jsonResponse, methodNotAllowed } from "../_shared/http.ts";

export interface HealthDeps {
    now(): Date;
}

export function createHealthHandler(deps: HealthDeps) {
    return function handler(request: Request): Promise<Response> {
        if (!isSecureRequest(request)) {
            return Promise.resolve(
                errorResponse(400, "insecure_request", "Solo se aceptan peticiones HTTPS."),
            );
        }
        if (request.method !== "GET" && request.method !== "HEAD") {
            return Promise.resolve(methodNotAllowed(["GET", "HEAD"]));
        }
        const headers = {
            "Content-Type": "application/json; charset=utf-8",
            "Cache-Control": "no-store",
        };
        if (request.method === "HEAD") {
            return Promise.resolve(new Response(null, { status: 200, headers }));
        }
        return Promise.resolve(
            jsonResponse(200, { status: "ok", time: deps.now().toISOString() }),
        );
    };
}
