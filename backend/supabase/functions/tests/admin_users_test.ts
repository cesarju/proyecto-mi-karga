import { assertEquals } from "jsr:@std/assert@1";
import type { AccountLookup, TokenVerifier } from "../_shared/auth.ts";
import type { UserRow } from "../_shared/validation.ts";
import {
    type AdminUserStore,
    createAdminUsersHandler,
    type CreateUserInput,
    type UpdateUserInput,
} from "../admin-users/handler.ts";

const ADMIN_UID = "uid_admin_001";
const DRIVER_UID = "uid_driver_001";

const ADMIN_ROW: UserRow = {
    id: ADMIN_UID,
    name: "Administrador MiKarga",
    username: "admin",
    email: "admin@mikarga.bo",
    role: "admin",
    store_id: null,
    active: true,
    created_at: "2026-11-26T10:00:00+00:00",
};

const DRIVER_ROW: UserRow = {
    id: DRIVER_UID,
    name: "Juan Quispe",
    username: "jquispe",
    email: "juan.quispe@mikarga.bo",
    role: "driver",
    store_id: null,
    active: true,
    created_at: "2026-11-26T10:00:00+00:00",
};

class FakeStore implements AdminUserStore {
    users: UserRow[] = [ADMIN_ROW, DRIVER_ROW];
    created: CreateUserInput | null = null;
    updated: UpdateUserInput | null = null;
    toggled: { userId: string; active: boolean } | null = null;
    claimUserId: string | null = null;

    list(): Promise<UserRow[]> {
        return Promise.resolve(this.users);
    }

    create(input: CreateUserInput): Promise<UserRow> {
        this.created = input;
        return Promise.resolve({
            ...DRIVER_ROW,
            id: "uid_new_001",
            name: input.name,
            username: input.username,
            email: input.email,
            role: input.role,
            store_id: input.storeId,
        });
    }

    update(input: UpdateUserInput): Promise<UserRow> {
        this.updated = input;
        return Promise.resolve({
            ...DRIVER_ROW,
            id: input.userId,
            name: input.name,
            username: input.username,
            email: input.email,
            role: input.role,
            store_id: input.storeId,
        });
    }

    setActive(userId: string, active: boolean): Promise<UserRow> {
        this.toggled = { userId, active };
        return Promise.resolve({ ...DRIVER_ROW, id: userId, active });
    }

    setAccessClaim(userId: string): Promise<UserRow> {
        this.claimUserId = userId;
        return Promise.resolve({ ...DRIVER_ROW, id: userId });
    }
}

const verifyToken: TokenVerifier = (token) => {
    switch (token) {
        case "admin-token":
            return Promise.resolve({ uid: ADMIN_UID, email: "admin@mikarga.bo" });
        case "driver-token":
            return Promise.resolve({ uid: DRIVER_UID, email: "juan.quispe@mikarga.bo" });
        case "inactive-token":
            return Promise.resolve({ uid: "uid_inactive_001", email: "inactivo@mikarga.bo" });
        default:
            return Promise.resolve(null);
    }
};

const lookupAccount: AccountLookup = (uid) => {
    switch (uid) {
        case ADMIN_UID:
            return Promise.resolve({ role: "admin", active: true });
        case DRIVER_UID:
            return Promise.resolve({ role: "driver", active: true });
        case "uid_inactive_001":
            return Promise.resolve({ role: "admin", active: false });
        default:
            return Promise.resolve(null);
    }
};

function build(store: FakeStore) {
    return createAdminUsersHandler({ verifyToken, lookupAccount, store });
}

function post(body: unknown, token?: string): Request {
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (token !== undefined) {
        headers.Authorization = `Bearer ${token}`;
    }
    return new Request("https://mikarga.test/functions/v1/admin-users", {
        method: "POST",
        headers,
        body: JSON.stringify(body),
    });
}

Deno.test("admin-users: admin lista usuarios", async () => {
    const store = new FakeStore();
    const response = await build(store)(post({ action: "list" }, "admin-token"));
    assertEquals(response.status, 200);
    const body = await response.json() as { users: UserRow[] };
    assertEquals(body.users.length, 2);
});

Deno.test("admin-users: sin token devuelve 401", async () => {
    const response = await build(new FakeStore())(post({ action: "list" }));
    assertEquals(response.status, 401);
});

Deno.test("admin-users: token invalido devuelve 401", async () => {
    const response = await build(new FakeStore())(post({ action: "list" }, "token-falso"));
    assertEquals(response.status, 401);
});

Deno.test("admin-users: rol no autorizado devuelve 403", async () => {
    const response = await build(new FakeStore())(post({ action: "list" }, "driver-token"));
    assertEquals(response.status, 403);
});

Deno.test("admin-users: usuario inactivo devuelve 403", async () => {
    const response = await build(new FakeStore())(post({ action: "list" }, "inactive-token"));
    assertEquals(response.status, 403);
});

Deno.test("admin-users: crea un usuario valido", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post(
            {
                action: "create",
                name: "Nuevo Conductor",
                username: "nconductor",
                email: "nuevo@mikarga.bo",
                password: "secreto123",
                role: "driver",
            },
            "admin-token",
        ),
    );
    assertEquals(response.status, 201);
    assertEquals(store.created?.username, "nconductor");
    assertEquals(store.created?.storeId, null);
    assertEquals(store.created?.role, "driver");
});

Deno.test("admin-users: rol store exige storeId", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post(
            {
                action: "create",
                name: "Tienda Nueva",
                username: "tiendanueva",
                email: "tienda@mikarga.bo",
                password: "secreto123",
                role: "store",
            },
            "admin-token",
        ),
    );
    assertEquals(response.status, 422);
    assertEquals(store.created, null);
});

Deno.test("admin-users: crea usuario store con storeId valido", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post(
            {
                action: "create",
                name: "Tienda Nueva",
                username: "tiendanueva",
                email: "tienda@mikarga.bo",
                password: "secreto123",
                role: "store",
                storeId: "10000000-0000-4000-8000-000000000001",
            },
            "admin-token",
        ),
    );
    assertEquals(response.status, 201);
    assertEquals(store.created?.storeId, "10000000-0000-4000-8000-000000000001");
});

Deno.test("admin-users: rechaza contrasena corta", async () => {
    const response = await build(new FakeStore())(
        post(
            {
                action: "create",
                name: "Nuevo",
                username: "nuevo",
                email: "nuevo@mikarga.bo",
                password: "123",
                role: "driver",
            },
            "admin-token",
        ),
    );
    assertEquals(response.status, 422);
});

Deno.test("admin-users: actualiza nombre y rol", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post(
            {
                action: "update",
                userId: DRIVER_UID,
                name: "Juan Quispe Actualizado",
                username: "jquispe",
                email: "juan.quispe@mikarga.bo",
                role: "logistics",
            },
            "admin-token",
        ),
    );
    assertEquals(response.status, 200);
    assertEquals(store.updated?.role, "logistics");
    assertEquals(store.updated?.storeId, null);
});

Deno.test("admin-users: desactiva a otro usuario", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post({ action: "setActive", userId: DRIVER_UID, active: false }, "admin-token"),
    );
    assertEquals(response.status, 200);
    assertEquals(store.toggled?.active, false);
});

Deno.test("admin-users: el admin no puede desactivarse a si mismo", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post({ action: "setActive", userId: ADMIN_UID, active: false }, "admin-token"),
    );
    assertEquals(response.status, 409);
    assertEquals(store.toggled, null);
});

Deno.test("admin-users: repara el claim de acceso de un usuario", async () => {
    const store = new FakeStore();
    const response = await build(store)(
        post({ action: "setAccessClaim", userId: DRIVER_UID }, "admin-token"),
    );
    assertEquals(response.status, 200);
    assertEquals(store.claimUserId, DRIVER_UID);
});

Deno.test("admin-users: setAccessClaim exige userId", async () => {
    const store = new FakeStore();
    const response = await build(store)(post({ action: "setAccessClaim" }, "admin-token"));
    assertEquals(response.status, 422);
    assertEquals(store.claimUserId, null);
});

Deno.test("admin-users: accion desconocida devuelve 400", async () => {
    const response = await build(new FakeStore())(post({ action: "borrarTodo" }, "admin-token"));
    assertEquals(response.status, 400);
});
