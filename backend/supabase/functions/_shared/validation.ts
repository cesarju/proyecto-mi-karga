/** Tipos y validacion de entrada compartidos. TypeScript estricto, sin `any`. */

export const ROLES = ["admin", "logistics", "driver", "store"] as const;
export type Role = (typeof ROLES)[number];

/** Fila de la tabla public.users tal como la devuelve PostgREST. */
export interface UserRow {
    id: string;
    name: string;
    username: string;
    email: string;
    role: Role;
    store_id: string | null;
    active: boolean;
    created_at: string;
}

export const USERNAME_PATTERN = /^[a-zA-Z0-9._-]{3,32}$/;
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const UUID_PATTERN =
    /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

/** Devuelve el string recortado o null si no es un string. */
export function asTrimmedString(value: unknown): string | null {
    return typeof value === "string" ? value.trim() : null;
}

/** Normaliza y valida un nombre de usuario (minusculas). */
export function parseUsername(value: unknown): string | null {
    const username = asTrimmedString(value)?.toLowerCase() ?? null;
    if (username === null || !USERNAME_PATTERN.test(username)) {
        return null;
    }
    return username;
}

/** Normaliza y valida un correo electronico. */
export function parseEmail(value: unknown): string | null {
    const email = asTrimmedString(value)?.toLowerCase() ?? null;
    if (email === null || email.length > 254 || !EMAIL_PATTERN.test(email)) {
        return null;
    }
    return email;
}

/** Valida el rol contra el enum de la base de datos. */
export function parseRole(value: unknown): Role | null {
    if (typeof value !== "string") {
        return null;
    }
    return (ROLES as readonly string[]).includes(value) ? (value as Role) : null;
}

/** Contrasena inicial de Firebase: entre 8 y 128 caracteres. */
export function parsePassword(value: unknown): string | null {
    if (typeof value !== "string") {
        return null;
    }
    return value.length >= 8 && value.length <= 128 ? value : null;
}

/** UUID valido (incluye los ids de tienda del seed). */
export function isUuid(value: unknown): value is string {
    return typeof value === "string" && UUID_PATTERN.test(value);
}

/**
 * Id de usuario: es el uid de Firebase (texto), no un UUID. Se acepta
 * cualquier cadena no vacia de hasta 128 caracteres sin espacios.
 */
export function parseUserId(value: unknown): string | null {
    const userId = asTrimmedString(value);
    if (userId === null || userId.length === 0 || userId.length > 128) {
        return null;
    }
    return /^[A-Za-z0-9._:-]+$/.test(userId) ? userId : null;
}

/** Nombre visible: 1 a 120 caracteres. */
export function parseName(value: unknown): string | null {
    const name = asTrimmedString(value);
    if (name === null || name.length === 0 || name.length > 120) {
        return null;
    }
    return name;
}
