/** Fabrica del cliente Supabase con service role (solo Edge Functions). */

import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";

export function createServiceClient(): SupabaseClient {
    const url = Deno.env.get("SUPABASE_URL") ?? "";
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
    if (url.length === 0 || serviceRoleKey.length === 0) {
        throw new Error("Faltan SUPABASE_URL o SUPABASE_SERVICE_ROLE_KEY.");
    }
    return createClient(url, serviceRoleKey, {
        auth: { persistSession: false, autoRefreshToken: false },
    });
}
