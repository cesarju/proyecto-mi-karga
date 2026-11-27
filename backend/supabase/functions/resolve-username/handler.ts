/**
 * POST /functions/v1/resolve-username
 * Body: { "username": "jquispe" }
 *
 * Devuelve { "email": "..." } si el usuario activo existe. Si no existe,
 * responde 404 con un mensaje generico para no filtrar que cuentas existen.
 * Es publica: la app la usa antes del login.
 */

import {
    errorResponse,
    isSecureRequest,
    jsonResponse,
    methodNotAllowed,
    readJsonObject,
} from "../_shared/http.ts";
import { parseUsername } from "../_shared/validation.ts";

export interface ResolveUsernameDeps {
    lookupEmailByUsername: (username: string) => Promise<string | null>;
}

const NOT_FOUND = {
    error: { code: "not_found", message: "No se encontro una cuenta con ese usuario." },
} as const;

export function createResolveUsernameHandler(
    deps: ResolveUsernameDeps,
): (request: Request) => Promise<Response> {
    return async (request: Request): Promise<Response> => {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "https_required", "Se requiere HTTPS.");
        }
        if (request.method !== "POST") {
            return methodNotAllowed(["POST"]);
        }

        const body = await readJsonObject(request);
        if (body === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }

        const username = parseUsername(body.username);
        if (username === null) {
            return errorResponse(
                422,
                "validation_error",
                "El nombre de usuario debe tener entre 3 y 32 caracteres (letras, numeros, punto, guion o guion bajo).",
            );
        }

        const email = await deps.lookupEmailByUsername(username);
        if (email === null) {
            return jsonResponse(404, NOT_FOUND);
        }
        return jsonResponse(200, { email });
    };
}
