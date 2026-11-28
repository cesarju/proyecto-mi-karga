/**
 * Edge Function `positions`. Configura el cliente con service role y la clave
 * de Firebase; la logica de negocio vive en handler.ts.
 */

import { createAccountLookup } from "../_shared/accounts.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { createPositionsHandler } from "./handler.ts";
import type { PositionInput, PositionRecord } from "./handler.ts";

const client = createServiceClient();
const verificarToken = createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? "");
const buscarCuenta = createAccountLookup(client);

async function findRouteOwner(routeId: string): Promise<string | null> {
    const { data: ruta, error: errorRuta } = await client
        .from("routes")
        .select("load_id")
        .eq("id", routeId)
        .maybeSingle();
    if (errorRuta !== null || ruta === null) {
        return null;
    }
    const loadId: unknown = ruta.load_id;
    if (typeof loadId !== "string") {
        return null;
    }
    const { data: carga, error: errorCarga } = await client
        .from("loads")
        .select("driver_id")
        .eq("id", loadId)
        .maybeSingle();
    if (errorCarga !== null || carga === null) {
        return null;
    }
    const driverId: unknown = carga.driver_id;
    return typeof driverId === "string" ? driverId : null;
}

async function insertPosition(
    posicion: PositionInput,
    driverId: string,
): Promise<PositionRecord> {
    const fila = {
        client_id: posicion.clientId,
        route_id: posicion.routeId,
        driver_id: driverId,
        lat: posicion.lat,
        lng: posicion.lng,
        speed: posicion.speed,
        recorded_at: posicion.recordedAt,
    };
    const { data, error } = await client
        .from("vehicle_positions")
        .upsert(fila, { onConflict: "client_id", ignoreDuplicates: true })
        .select("id, client_id")
        .maybeSingle();
    if (error !== null) {
        throw new Error(error.message);
    }
    if (data !== null) {
        return {
            id: String(data.id),
            clientId: String(data.client_id),
            duplicate: false,
        };
    }
    const { data: existente, error: errorExistente } = await client
        .from("vehicle_positions")
        .select("id")
        .eq("client_id", posicion.clientId)
        .maybeSingle();
    if (errorExistente !== null || existente === null) {
        throw new Error("No se pudo resolver el client_id duplicado.");
    }
    return {
        id: String(existente.id),
        clientId: posicion.clientId,
        duplicate: true,
    };
}

const handler = createPositionsHandler({
    verifyToken: verificarToken,
    lookupAccount: buscarCuenta,
    findRouteOwner,
    insertPosition,
});

Deno.serve(handler);
