/**
 * Autorizacion de administradores a partir del JWT de Firebase.
 *
 * El token se verifica con las claves publicas de Google; luego se consulta el
 * rol en public.users (fuente de verdad de permisos). Un usuario inactivo o sin
 * perfil nunca pasa.
 */

import { bearerToken, errorResponse } from "./http.ts";
import type { Role } from "./validation.ts";

export interface VerifiedIdentity {
    uid: string;
    email: string | null;
}

export type TokenVerifier = (token: string) => Promise<VerifiedIdentity | null>;

export interface AccountStatus {
    role: Role;
    active: boolean;
}

export type AccountLookup = (uid: string) => Promise<AccountStatus | null>;

export interface AdminContext {
    uid: string;
    role: "admin";
}

export type AuthorizationResult =
    | { ok: true; context: AdminContext }
    | { ok: false; response: Response };

/** Exige token valido, perfil activo y rol admin. */
export async function authorizeAdmin(
    request: Request,
    verifyToken: TokenVerifier,
    lookupAccount: AccountLookup,
): Promise<AuthorizationResult> {
    const token = bearerToken(request);
    if (token === null) {
        return {
            ok: false,
            response: errorResponse(401, "unauthorized", "Token de autenticacion requerido."),
        };
    }

    const identity = await verifyToken(token);
    if (identity === null) {
        return {
            ok: false,
            response: errorResponse(401, "invalid_token", "Token invalido o expirado."),
        };
    }

    const account = await lookupAccount(identity.uid);
    if (account === null) {
        return {
            ok: false,
            response: errorResponse(403, "forbidden", "El usuario no tiene perfil en MiKarga."),
        };
    }
    if (!account.active) {
        return {
            ok: false,
            response: errorResponse(403, "inactive_user", "El usuario esta inactivo."),
        };
    }
    if (account.role !== "admin") {
        return {
            ok: false,
            response: errorResponse(403, "forbidden", "Se requiere el rol admin."),
        };
    }

    return { ok: true, context: { uid: identity.uid, role: "admin" } };
}
