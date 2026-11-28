/**
 * Resolucion de identificadores de ruta.
 *
 * El dispositivo conoce el external_id de la carga/ruta (p. ej.
 * `car-demo-supervision-1`), mientras que la base de datos usa UUID. Resolver
 * aqui evita depender de la red en el dispositivo y mantiene el modelo
 * offline-first: la posicion se guarda localmente con el external_id y el
 * backend la traduce antes de validar propiedad.
 */

import type { SupabaseClient } from "npm:@supabase/supabase-js@2";
import { isUuid } from "./validation.ts";

export interface ResolvedRoute {
    id: string;
    loadId: string;
    driverId: string | null;
}

export type RouteResolver = (identificador: string) => Promise<ResolvedRoute | null>;

/** Fabrica del resolvedor usando el cliente de service role. */
export function createRouteResolver(client: SupabaseClient): RouteResolver {
    return async (identificador: string): Promise<ResolvedRoute | null> => {
        let id = isUuid(identificador) ? identificador : null;

        if (id === null) {
            const { data: ruta, error } = await client
                .from("routes")
                .select("id")
                .eq("external_id", identificador)
                .maybeSingle();
            if (error === null && ruta !== null && typeof ruta.id === "string") {
                id = ruta.id;
            }
        }

        if (id === null) {
            const { data: carga, error } = await client
                .from("loads")
                .select("id")
                .eq("external_id", identificador)
                .maybeSingle();
            if (error === null && carga !== null && typeof carga.id === "string") {
                const { data: ruta, error: errorRuta } = await client
                    .from("routes")
                    .select("id")
                    .eq("load_id", carga.id)
                    .order("created_at", { ascending: false })
                    .limit(1)
                    .maybeSingle();
                if (errorRuta === null && ruta !== null && typeof ruta.id === "string") {
                    id = ruta.id;
                }
            }
        }

        if (id === null) {
            return null;
        }

        const { data: ruta, error: errorRuta } = await client
            .from("routes")
            .select("id, load_id")
            .eq("id", id)
            .maybeSingle();
        if (errorRuta !== null || ruta === null || typeof ruta.load_id !== "string") {
            return null;
        }
        const { data: carga, error: errorCarga } = await client
            .from("loads")
            .select("driver_id")
            .eq("id", ruta.load_id)
            .maybeSingle();
        if (errorCarga !== null || carga === null) {
            return null;
        }
        const driverId: unknown = carga.driver_id;
        return {
            id: String(ruta.id),
            loadId: ruta.load_id,
            driverId: typeof driverId === "string" ? driverId : null,
        };
    };
}
