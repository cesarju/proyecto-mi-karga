/**
 * Cliente de Firebase Auth Admin API (REST).
 *
 * Se usa la API REST de Identity Toolkit en lugar del SDK `firebase-admin`
 * porque el SDK de Node no es compatible de forma nativa con el runtime Deno de
 * las Edge Functions. La autenticacion se hace con una cuenta de servicio:
 *
 *   FIREBASE_SERVICE_ACCOUNT = {"client_email":"...","private_key":"...","project_id":"..."}
 *   FIREBASE_PROJECT_ID      = opcional, sobreescribe project_id
 *
 * Nunca se registra la clave privada ni el token de acceso.
 */

import { importPKCS8, SignJWT } from "npm:jose@5";
import { ServiceError } from "./errors.ts";

const TOKEN_URL = "https://oauth2.googleapis.com/token";
const IDENTITY_BASE = "https://identitytoolkit.googleapis.com/v1/projects";
const SCOPES = [
    "https://www.googleapis.com/auth/identitytoolkit",
    "https://www.googleapis.com/auth/userinfo.email",
    "https://www.googleapis.com/auth/cloud-platform",
].join(" ");

export interface ServiceAccount {
    client_email: string;
    private_key: string;
    project_id: string;
}

export interface CreateFirebaseUserInput {
    email: string;
    password: string;
    displayName: string;
}

export interface UpdateFirebaseUserInput {
    email?: string;
    displayName?: string;
}

export interface FirebaseAdmin {
    createUser(input: CreateFirebaseUserInput): Promise<string>;
    updateUser(uid: string, input: UpdateFirebaseUserInput): Promise<void>;
    setClaims(uid: string, claims: Record<string, unknown>): Promise<void>;
    setDisabled(uid: string, disabled: boolean): Promise<void>;
    deleteUser(uid: string): Promise<void>;
}

interface CachedToken {
    value: string;
    expiresAtMs: number;
}

export function parseServiceAccount(raw: string | undefined): ServiceAccount | null {
    if (raw === undefined || raw.trim().length === 0) {
        return null;
    }
    try {
        const parsed: unknown = JSON.parse(raw);
        if (typeof parsed !== "object" || parsed === null) {
            return null;
        }
        const record = parsed as Record<string, unknown>;
        const clientEmail = record.client_email;
        const privateKey = record.private_key;
        const projectId = record.project_id;
        if (
            typeof clientEmail !== "string" ||
            typeof privateKey !== "string" ||
            typeof projectId !== "string"
        ) {
            return null;
        }
        return { client_email: clientEmail, private_key: privateKey, project_id: projectId };
    } catch {
        return null;
    }
}

const FIREBASE_MESSAGES: Record<string, string> = {
    EMAIL_EXISTS: "El correo ya esta registrado en Firebase.",
    DUPLICATE_EMAIL: "El correo ya esta registrado en Firebase.",
    INVALID_EMAIL: "El correo no es valido.",
    WEAK_PASSWORD: "La contrasena es demasiado debil.",
    USER_NOT_FOUND: "La cuenta de Firebase no existe.",
    INVALID_ID_TOKEN: "El token de Firebase no es valido.",
};

function firebaseErrorMessage(payload: unknown): string {
    if (typeof payload !== "object" || payload === null) {
        return "Firebase rechazo la operacion.";
    }
    const error = (payload as Record<string, unknown>).error;
    if (typeof error === "object" && error !== null) {
        const message = (error as Record<string, unknown>).message;
        if (typeof message === "string" && message.length > 0) {
            const clave = message.split(" ")[0] ?? message;
            return FIREBASE_MESSAGES[clave] ?? message;
        }
    }
    return "Firebase rechazo la operacion.";
}

/**
 * Proveedor de access tokens con cuenta de servicio. Lo reutilizan tanto el
 * Admin API como el envio FCM HTTP v1 (cambiando unicamente el scope).
 */
export function createGoogleAccessTokenProvider(
    scope: string,
    serviceAccountRaw: string | undefined,
): (() => Promise<string>) | null {
    const serviceAccount = parseServiceAccount(serviceAccountRaw);
    if (serviceAccount === null) {
        return null;
    }
    let cachedToken: CachedToken | null = null;

    return async function accessToken(): Promise<string> {
        const nowMs = Date.now();
        if (cachedToken !== null && cachedToken.expiresAtMs > nowMs + 60_000) {
            return cachedToken.value;
        }

        const nowSeconds = Math.floor(nowMs / 1000);
        let privateKey;
        try {
            privateKey = await importPKCS8(serviceAccount.private_key, "RS256");
        } catch {
            throw new ServiceError(
                "firebase_not_configured",
                "La credencial de Firebase no es valida.",
                503,
            );
        }

        const assertion = await new SignJWT({ scope })
            .setProtectedHeader({ alg: "RS256", typ: "JWT" })
            .setIssuer(serviceAccount.client_email)
            .setSubject(serviceAccount.client_email)
            .setAudience(TOKEN_URL)
            .setIssuedAt(nowSeconds)
            .setExpirationTime(nowSeconds + 3600)
            .sign(privateKey);

        const response = await fetch(TOKEN_URL, {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body: new URLSearchParams({
                grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
                assertion,
            }),
        });

        const raw = await response.text();
        let payload: unknown = {};
        if (raw.length > 0) {
            try {
                payload = JSON.parse(raw);
            } catch {
                payload = {};
            }
        }
        if (!response.ok) {
            throw new ServiceError(
                "firebase_unavailable",
                "No se pudo autenticar con Firebase.",
                502,
            );
        }

        const record = payload as Record<string, unknown>;
        const token = record.access_token;
        const expiresIn = record.expires_in;
        if (typeof token !== "string" || typeof expiresIn !== "number") {
            throw new ServiceError(
                "firebase_unavailable",
                "Respuesta invalida de Firebase.",
                502,
            );
        }
        cachedToken = { value: token, expiresAtMs: nowMs + expiresIn * 1000 };
        return token;
    };
}

/** Crea el cliente admin, o null si faltan las credenciales. */
export function createFirebaseAdminFromEnv(
    serviceAccountRaw: string | undefined,
    projectIdOverride: string | undefined,
): FirebaseAdmin | null {
    const serviceAccount = parseServiceAccount(serviceAccountRaw);
    if (serviceAccount === null) {
        return null;
    }
    const projectId = (projectIdOverride ?? "").trim() || serviceAccount.project_id;
    const accessToken = createGoogleAccessTokenProvider(SCOPES, serviceAccountRaw);
    if (accessToken === null) {
        return null;
    }
    const tokenProvider: () => Promise<string> = accessToken;

    async function call(
        path: string,
        body: Record<string, unknown>,
    ): Promise<Record<string, unknown>> {
        const token = await tokenProvider();
        const response = await fetch(`${IDENTITY_BASE}/${projectId}${path}`, {
            method: "POST",
            headers: {
                "Authorization": `Bearer ${token}`,
                "Content-Type": "application/json",
            },
            body: JSON.stringify(body),
        });
        const raw = await response.text();
        let payload: unknown = {};
        if (raw.length > 0) {
            try {
                payload = JSON.parse(raw);
            } catch {
                payload = {};
            }
        }
        if (!response.ok) {
            throw new ServiceError("firebase_error", firebaseErrorMessage(payload), 409);
        }
        if (typeof payload !== "object" || payload === null || Array.isArray(payload)) {
            return {};
        }
        return payload as Record<string, unknown>;
    }

    return {
        async createUser(input: CreateFirebaseUserInput): Promise<string> {
            const payload = await call("/accounts", {
                email: input.email,
                password: input.password,
                displayName: input.displayName,
                emailVerified: false,
            });
            const uid = payload.localId;
            if (typeof uid !== "string" || uid.length === 0) {
                throw new ServiceError("firebase_error", "Firebase no devolvio el uid.", 502);
            }
            return uid;
        },

        async updateUser(uid: string, input: UpdateFirebaseUserInput): Promise<void> {
            const body: Record<string, unknown> = { localId: uid };
            if (input.email !== undefined) {
                body.email = input.email;
            }
            if (input.displayName !== undefined) {
                body.displayName = input.displayName;
            }
            if (Object.keys(body).length > 1) {
                await call("/accounts:update", body);
            }
        },

        async setClaims(uid: string, claims: Record<string, unknown>): Promise<void> {
            // Supabase Third-party Auth solo trata el ID token como
            // `authenticated` cuando incluye este custom claim.
            await call("/accounts:update", {
                localId: uid,
                customAttributes: JSON.stringify(claims),
            });
        },

        async setDisabled(uid: string, disabled: boolean): Promise<void> {
            await call("/accounts:update", { localId: uid, disableUser: disabled });
        },

        async deleteUser(uid: string): Promise<void> {
            await call("/accounts:delete", { localId: uid });
        },
    };
}
