/**
 * POST /functions/v1/admin-users
 *
 * Configuracion de produccion:
 *   FIREBASE_PROJECT_ID       -> proyecto Firebase (verificacion de tokens)
 *   FIREBASE_SERVICE_ACCOUNT  -> JSON de la cuenta de servicio (crear/editar cuentas)
 *   SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY -> inyectadas por Supabase
 */

import {
    type AdminUserStore,
    createAdminUsersHandler,
    type CreateUserInput,
    type UpdateUserInput,
} from "./handler.ts";
import type { AccountStatus } from "../_shared/auth.ts";
import { ServiceError } from "../_shared/errors.ts";
import { createFirebaseAdminFromEnv, type FirebaseAdmin } from "../_shared/firebase_admin.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { parseRole, type UserRow } from "../_shared/validation.ts";

const USER_COLUMNS = "id,name,username,email,role,store_id,active,created_at";

const client = createServiceClient();
const firebase: FirebaseAdmin | null = createFirebaseAdminFromEnv(
    Deno.env.get("FIREBASE_SERVICE_ACCOUNT"),
    Deno.env.get("FIREBASE_PROJECT_ID"),
);

interface DbError {
    code?: string;
    message: string;
}

function toServiceError(error: DbError | null): ServiceError {
    if (error?.code === "23505") {
        return new ServiceError("conflict", "El nombre de usuario o el correo ya existe.", 409);
    }
    if (error?.code === "23503") {
        return new ServiceError("invalid_store", "La tienda indicada no existe.", 422);
    }
    if (error !== null) {
        console.error("admin-users: error de base de datos", error.message);
    }
    return new ServiceError("database_error", "No se pudo guardar el usuario.", 500);
}

function requireFirebase(): FirebaseAdmin {
    if (firebase === null) {
        throw new ServiceError(
            "firebase_not_configured",
            "La cuenta de servicio de Firebase no esta configurada.",
            503,
        );
    }
    return firebase;
}

async function safeDeleteFirebaseUser(uid: string): Promise<void> {
    try {
        await requireFirebase().deleteUser(uid);
    } catch (error) {
        console.error("admin-users: no se pudo revertir la cuenta Firebase", error);
    }
}

async function writeAudit(actorUid: string, action: string, entity: string): Promise<void> {
    try {
        const { error } = await client.from("audit_log").insert({
            user_id: actorUid,
            action,
            entity,
        });
        if (error !== null) {
            console.error("admin-users: no se pudo escribir audit_log", error.message);
        }
    } catch (error) {
        console.error("admin-users: no se pudo escribir audit_log", error);
    }
}

const store: AdminUserStore = {
    async list(): Promise<UserRow[]> {
        const { data, error } = await client
            .from("users")
            .select(USER_COLUMNS)
            .order("name", { ascending: true });

        if (error !== null) {
            throw toServiceError(error);
        }
        return (data ?? []) as unknown as UserRow[];
    },

    async create(input: CreateUserInput, actorUid: string): Promise<UserRow> {
        const admin = requireFirebase();
        const uid = await admin.createUser({
            email: input.email,
            password: input.password,
            displayName: input.name,
        });
        // Sin este claim Supabase trata el token Firebase como `anon`.
        await admin.setClaims(uid, { role: "authenticated" });

        const { data, error } = await client
            .from("users")
            .insert({
                id: uid,
                name: input.name,
                username: input.username,
                email: input.email,
                role: input.role,
                store_id: input.storeId,
                active: true,
            })
            .select(USER_COLUMNS)
            .single();

        if (error !== null || data === null) {
            await safeDeleteFirebaseUser(uid);
            throw toServiceError(error);
        }

        await writeAudit(actorUid, "user.create", `users:${uid}`);
        return data as unknown as UserRow;
    },

    async update(input: UpdateUserInput, actorUid: string): Promise<UserRow> {
        const { data: current, error: readError } = await client
            .from("users")
            .select("email,name")
            .eq("id", input.userId)
            .maybeSingle();

        if (readError !== null) {
            throw toServiceError(readError);
        }
        if (current === null) {
            throw new ServiceError("not_found", "El usuario no existe.", 404);
        }

        const previous = current as unknown as { email: string; name: string };
        const identityChanged = previous.email !== input.email || previous.name !== input.name;

        if (identityChanged) {
            await requireFirebase().updateUser(input.userId, {
                email: input.email,
                displayName: input.name,
            });
        }

        const { data, error } = await client
            .from("users")
            .update({
                name: input.name,
                username: input.username,
                email: input.email,
                role: input.role,
                store_id: input.storeId,
            })
            .eq("id", input.userId)
            .select(USER_COLUMNS)
            .single();

        if (error !== null || data === null) {
            if (identityChanged && firebase !== null) {
                try {
                    await firebase.updateUser(input.userId, {
                        email: previous.email,
                        displayName: previous.name,
                    });
                } catch (revertError) {
                    console.error("admin-users: no se pudo revertir Firebase", revertError);
                }
            }
            throw toServiceError(error);
        }

        await writeAudit(actorUid, "user.update", `users:${input.userId}`);
        return data as unknown as UserRow;
    },

    async setActive(userId: string, active: boolean, actorUid: string): Promise<UserRow> {
        const { data: current, error: readError } = await client
            .from("users")
            .select("active")
            .eq("id", userId)
            .maybeSingle();

        if (readError !== null) {
            throw toServiceError(readError);
        }
        if (current === null) {
            throw new ServiceError("not_found", "El usuario no existe.", 404);
        }
        const previousActive = (current as unknown as { active: boolean }).active;

        await requireFirebase().setDisabled(userId, !active);

        const { data, error } = await client
            .from("users")
            .update({ active })
            .eq("id", userId)
            .select(USER_COLUMNS)
            .single();

        if (error !== null || data === null) {
            try {
                await requireFirebase().setDisabled(userId, !previousActive);
            } catch (revertError) {
                console.error(
                    "admin-users: no se pudo revertir el estado en Firebase",
                    revertError,
                );
            }
            throw toServiceError(error);
        }

        await writeAudit(actorUid, active ? "user.activate" : "user.deactivate", `users:${userId}`);
        return data as unknown as UserRow;
    },

    async setAccessClaim(userId: string, actorUid: string): Promise<UserRow> {
        const { data, error } = await client
            .from("users")
            .select(USER_COLUMNS)
            .eq("id", userId)
            .maybeSingle();

        if (error !== null) {
            throw toServiceError(error);
        }
        if (data === null) {
            throw new ServiceError("not_found", "El usuario no existe.", 404);
        }

        await requireFirebase().setClaims(userId, { role: "authenticated" });
        await writeAudit(actorUid, "user.set_access_claim", `users:${userId}`);
        return data as unknown as UserRow;
    },
};

const handler = createAdminUsersHandler({
    verifyToken: createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? ""),
    lookupAccount: async (uid: string): Promise<AccountStatus | null> => {
        const { data, error } = await client
            .from("users")
            .select("role,active")
            .eq("id", uid)
            .maybeSingle();

        if (error !== null || data === null) {
            return null;
        }
        const record = data as unknown as { role: unknown; active: unknown };
        const role = parseRole(record.role);
        if (role === null || typeof record.active !== "boolean") {
            return null;
        }
        return { role, active: record.active };
    },
    store,
});

Deno.serve(handler);
