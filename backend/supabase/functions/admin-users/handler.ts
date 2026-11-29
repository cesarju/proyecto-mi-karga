/**
 * POST /functions/v1/admin-users
 * Body: { "action": "list" | "create" | "update" | "setActive" | "setAccessClaim", ... }
 *
 * Solo accesible con un Firebase ID token valido cuyo perfil en public.users
 * tenga rol `admin` y este activo.
 *
 * Acciones:
 *   list      -> { users: UserRow[] }
 *   create    -> { user: UserRow }   (crea cuenta Firebase + fila en users)
 *   update    -> { user: UserRow }   (datos y rol; no cambia la contrasena)
 *   setActive -> { user: UserRow }   (activa/desactiva en Firebase y users)
 *   setAccessClaim -> { user: UserRow } (repara el claim `role=authenticated`
 *                   exigido por Supabase Third-party Auth)
 */

import { type AccountLookup, authorizeAdmin, type TokenVerifier } from "../_shared/auth.ts";
import { ServiceError } from "../_shared/errors.ts";
import {
    errorResponse,
    isSecureRequest,
    jsonResponse,
    methodNotAllowed,
    readJsonObject,
} from "../_shared/http.ts";
import {
    isUuid,
    parseEmail,
    parseName,
    parsePassword,
    parseRole,
    parseUserId,
    parseUsername,
    type Role,
    type UserRow,
} from "../_shared/validation.ts";

export interface CreateUserInput {
    name: string;
    username: string;
    email: string;
    password: string;
    role: Role;
    storeId: string | null;
}

export interface UpdateUserInput {
    userId: string;
    name: string;
    username: string;
    email: string;
    role: Role;
    storeId: string | null;
}

export interface AdminUserStore {
    list(): Promise<UserRow[]>;
    create(input: CreateUserInput, actorUid: string): Promise<UserRow>;
    update(input: UpdateUserInput, actorUid: string): Promise<UserRow>;
    setActive(userId: string, active: boolean, actorUid: string): Promise<UserRow>;
    setAccessClaim(userId: string, actorUid: string): Promise<UserRow>;
}

export interface AdminUsersDeps {
    verifyToken: TokenVerifier;
    lookupAccount: AccountLookup;
    store: AdminUserStore;
}

type Parsed<T> = { ok: true; value: T } | { ok: false; message: string };

function parseStoreAssignment(role: Role, rawStoreId: unknown): Parsed<string | null> {
    if (role !== "store") {
        return { ok: true, value: null };
    }
    if (!isUuid(rawStoreId)) {
        return { ok: false, message: "El rol store requiere un storeId valido." };
    }
    return { ok: true, value: rawStoreId };
}

function parseCreateInput(body: Record<string, unknown>): Parsed<CreateUserInput> {
    const name = parseName(body.name);
    const username = parseUsername(body.username);
    const email = parseEmail(body.email);
    const password = parsePassword(body.password);
    const role = parseRole(body.role);

    if (name === null) {
        return { ok: false, message: "El nombre es obligatorio (maximo 120 caracteres)." };
    }
    if (username === null) {
        return {
            ok: false,
            message:
                "El usuario debe tener entre 3 y 32 caracteres (letras, numeros, punto, guion o guion bajo).",
        };
    }
    if (email === null) {
        return { ok: false, message: "El correo no es valido." };
    }
    if (password === null) {
        return { ok: false, message: "La contrasena debe tener entre 8 y 128 caracteres." };
    }
    if (role === null) {
        return { ok: false, message: "El rol no es valido." };
    }

    const store = parseStoreAssignment(role, body.storeId);
    if (!store.ok) {
        return store;
    }
    return {
        ok: true,
        value: { name, username, email, password, role, storeId: store.value },
    };
}

function parseUpdateInput(body: Record<string, unknown>): Parsed<UpdateUserInput> {
    const userId = parseUserId(body.userId);
    const name = parseName(body.name);
    const username = parseUsername(body.username);
    const email = parseEmail(body.email);
    const role = parseRole(body.role);

    if (userId === null) {
        return { ok: false, message: "El userId no es valido." };
    }
    if (name === null) {
        return { ok: false, message: "El nombre es obligatorio (maximo 120 caracteres)." };
    }
    if (username === null) {
        return {
            ok: false,
            message:
                "El usuario debe tener entre 3 y 32 caracteres (letras, numeros, punto, guion o guion bajo).",
        };
    }
    if (email === null) {
        return { ok: false, message: "El correo no es valido." };
    }
    if (role === null) {
        return { ok: false, message: "El rol no es valido." };
    }

    const store = parseStoreAssignment(role, body.storeId);
    if (!store.ok) {
        return store;
    }
    return {
        ok: true,
        value: { userId, name, username, email, role, storeId: store.value },
    };
}

export function createAdminUsersHandler(
    deps: AdminUsersDeps,
): (request: Request) => Promise<Response> {
    return async (request: Request): Promise<Response> => {
        if (!isSecureRequest(request)) {
            return errorResponse(400, "https_required", "Se requiere HTTPS.");
        }
        if (request.method !== "POST") {
            return methodNotAllowed(["POST"]);
        }

        const authorization = await authorizeAdmin(request, deps.verifyToken, deps.lookupAccount);
        if (!authorization.ok) {
            return authorization.response;
        }

        const body = await readJsonObject(request);
        if (body === null) {
            return errorResponse(400, "invalid_body", "El cuerpo debe ser un objeto JSON.");
        }

        const action = body.action;
        if (typeof action !== "string") {
            return errorResponse(400, "invalid_action", "Falta la accion.");
        }

        try {
            switch (action) {
                case "list": {
                    const users = await deps.store.list();
                    return jsonResponse(200, { users });
                }
                case "create": {
                    const parsed = parseCreateInput(body);
                    if (!parsed.ok) {
                        return errorResponse(422, "validation_error", parsed.message);
                    }
                    const user = await deps.store.create(parsed.value, authorization.context.uid);
                    return jsonResponse(201, { user });
                }
                case "update": {
                    const parsed = parseUpdateInput(body);
                    if (!parsed.ok) {
                        return errorResponse(422, "validation_error", parsed.message);
                    }
                    const user = await deps.store.update(parsed.value, authorization.context.uid);
                    return jsonResponse(200, { user });
                }
                case "setActive": {
                    const userId = parseUserId(body.userId);
                    const active = body.active;
                    if (userId === null || typeof active !== "boolean") {
                        return errorResponse(
                            422,
                            "validation_error",
                            "userId o active no son validos.",
                        );
                    }
                    if (userId === authorization.context.uid && !active) {
                        return errorResponse(
                            409,
                            "self_deactivation",
                            "No puedes desactivar tu propia cuenta.",
                        );
                    }
                    const user = await deps.store.setActive(
                        userId,
                        active,
                        authorization.context.uid,
                    );
                    return jsonResponse(200, { user });
                }
                case "setAccessClaim": {
                    const userId = parseUserId(body.userId);
                    if (userId === null) {
                        return errorResponse(422, "validation_error", "El userId no es valido.");
                    }
                    const user = await deps.store.setAccessClaim(
                        userId,
                        authorization.context.uid,
                    );
                    return jsonResponse(200, { user });
                }
                default:
                    return errorResponse(400, "invalid_action", "Accion no soportada.");
            }
        } catch (error) {
            if (error instanceof ServiceError) {
                return errorResponse(error.status, error.code, error.message);
            }
            console.error("admin-users: error inesperado", error);
            return errorResponse(500, "internal_error", "Ocurrio un error inesperado.");
        }
    };
}
