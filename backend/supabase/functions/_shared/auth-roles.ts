/** Autorizacion por rol para las Edge Functions de rutas y seguimiento. */

import { bearerToken, errorResponse } from "./http.ts";
import type { AccountLookup, TokenVerifier } from "./auth.ts";
import type { Role } from "./validation.ts";

export interface RoleContext {
    uid: string;
    role: Role;
}

export type RoleAuthorization =
    | { ok: true; context: RoleContext }
    | { ok: false; response: Response };

/** Exige token Firebase valido, usuario activo y uno de los roles permitidos. */
export async function authorizeRoles(
    request: Request,
    verifyToken: TokenVerifier,
    lookupAccount: AccountLookup,
    permitidos: readonly Role[],
): Promise<RoleAuthorization> {
    const token = bearerToken(request);
    if (token === null) {
        return {
            ok: false,
            response: errorResponse(401, "unauthorized", "Token de autenticacion requerido."),
        };
    }
    const identidad = await verifyToken(token);
    if (identidad === null) {
        return {
            ok: false,
            response: errorResponse(401, "invalid_token", "Token invalido o expirado."),
        };
    }
    const cuenta = await lookupAccount(identidad.uid);
    if (cuenta === null) {
        return {
            ok: false,
            response: errorResponse(403, "forbidden", "El usuario no tiene perfil en MiKarga."),
        };
    }
    if (!cuenta.active) {
        return {
            ok: false,
            response: errorResponse(403, "inactive_user", "El usuario esta inactivo."),
        };
    }
    if (!permitidos.includes(cuenta.role)) {
        return {
            ok: false,
            response: errorResponse(403, "forbidden", "Rol no autorizado para esta operacion."),
        };
    }
    return { ok: true, context: { uid: identidad.uid, role: cuenta.role } };
}
