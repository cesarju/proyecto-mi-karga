/**
 * Edge Function `positions`. Configura el cliente con service role y la clave
 * de Firebase; la logica de negocio vive en handler.ts.
 */

import { createAccountLookup } from "../_shared/accounts.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { createRouteResolver } from "../_shared/route-resolution.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { createPositionsHandler } from "./handler.ts";
import type { PositionInput, PositionRecord, ResolvedRouteOwner } from "./handler.ts";

const client = createServiceClient();
const verificarToken = createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? "");
const buscarCuenta = createAccountLookup(client);

const resolverRuta = createRouteResolver(client);

async function findRouteOwner(
    identificador: string,
): Promise<ResolvedRouteOwner | null> {
    const resuelta = await resolverRuta(identificador);
    if (resuelta === null) {
        return null;
    }
    return { routeId: resuelta.id, owner: resuelta.driverId };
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
