/**
 * POST /functions/v1/resolve-username
 * Configuracion de produccion: usa el cliente con service role para leer el
 * correo por nombre de usuario sin depender de RLS.
 */

import { createResolveUsernameHandler } from "./handler.ts";
import { createServiceClient } from "../_shared/supabase.ts";

const client = createServiceClient();

const handler = createResolveUsernameHandler({
    lookupEmailByUsername: async (username: string): Promise<string | null> => {
        const { data, error } = await client
            .from("users")
            .select("email")
            .eq("username", username)
            .eq("active", true)
            .maybeSingle();

        if (error !== null) {
            console.error("resolve-username: error de consulta", error.message);
            return null;
        }
        const email: unknown = data?.email;
        return typeof email === "string" ? email : null;
    },
});

Deno.serve(handler);
