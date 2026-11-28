/** Consulta del perfil de usuario (rol/estado) usada por las Edge Functions. */

import type { SupabaseClient } from "npm:@supabase/supabase-js@2";
import type { AccountLookup } from "./auth.ts";

/** Lee public.users con service role; la tabla es la fuente de verdad de roles. */
export function createAccountLookup(client: SupabaseClient): AccountLookup {
    return async (uid: string) => {
        const { data, error } = await client
            .from("users")
            .select("role, active")
            .eq("id", uid)
            .maybeSingle();
        if (error !== null || data === null) {
            return null;
        }
        const role: unknown = data.role;
        const active: unknown = data.active;
        if (typeof role !== "string" || typeof active !== "boolean") {
            return null;
        }
        const roles = ["admin", "logistics", "driver", "store"];
        if (!roles.includes(role)) {
            return null;
        }
        return { role: role as "admin" | "logistics" | "driver" | "store", active };
    };
}
