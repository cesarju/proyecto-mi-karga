/** Edge Function `dashboard`: inyecta las dependencias reales de FASE B5. */

import { createAccountLookup } from "../_shared/accounts.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { parseAllowedOrigins } from "../_shared/http.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { createDashboardHandler } from "./handler.ts";
import type { RpcResult } from "./handler.ts";

const client = createServiceClient();
const verificarToken = createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? "");
const buscarCuenta = createAccountLookup(client);
const FIRMA_SEGUNDOS = 3600;
const ORIGENES_PERMITIDOS = parseAllowedOrigins(Deno.env.get("DASHBOARD_ALLOWED_ORIGINS"));

async function displayName(uid: string): Promise<string | null> {
    const { data, error } = await client
        .from("users")
        .select("name")
        .eq("id", uid)
        .maybeSingle();
    if (error !== null || data === null) {
        return null;
    }
    const record = data as { name?: unknown };
    return typeof record.name === "string" && record.name.trim().length > 0 ? record.name : null;
}

const handler = createDashboardHandler({
    verifyToken: verificarToken,
    lookupAccount: buscarCuenta,
    displayName,
    async rpc(name, args): Promise<RpcResult> {
        const { data, error } = await client.rpc(name, args);
        return { data, error: error === null ? null : { message: error.message } };
    },
    async signedUrl(path): Promise<string> {
        const { data, error } = await client.storage
            .from("evidences")
            .createSignedUrl(path, FIRMA_SEGUNDOS);
        if (error !== null || data === null) {
            throw new Error(error?.message ?? "No se pudo firmar la evidencia.");
        }
        return data.signedUrl;
    },
    cors: { allowedOrigins: ORIGENES_PERMITIDOS },
});

Deno.serve(handler);
