/**
 * Edge Function `routes`. Solo aqui se lee la clave de servidor de Google;
 * los modulos del motor reciben las dependencias por parametro.
 */

import { createAccountLookup } from "../_shared/accounts.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { CachedDistanceMatrix, MemoryDistanceCache } from "../_shared/distance-cache.ts";
import { FallbackDistanceMatrix, HaversineDistanceMatrix } from "../_shared/distance-matrix.ts";
import type { DistanceMatrix } from "../_shared/distance-matrix.ts";
import { FallbackGeometry } from "../_shared/geometry-fallback.ts";
import type { Coordinate } from "../_shared/geo.ts";
import { GoogleDistanceMatrix } from "../_shared/google-distance-matrix.ts";
import { GoogleRoutesGeometry } from "../_shared/google-routes.ts";
import { OsrmGeometry } from "../_shared/osrm-routes.ts";
import { createRouteResolver } from "../_shared/route-resolution.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import { createRoutesHandler } from "./handler.ts";
import type { RouteData } from "./handler.ts";
import type { PlannedStop } from "../_shared/route-planner.ts";

// Plaza Murillo: origen de las rutas de demo del caso de estudio.
const PLANTA: Coordinate = { lat: -16.4897, lng: -68.1193 };

const client = createServiceClient();
const verificarToken = createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? "");
const buscarCuenta = createAccountLookup(client);
const claveGoogle = Deno.env.get("GOOGLE_MAPS_SERVER_KEY") ?? "";
const matrizBase: DistanceMatrix = new FallbackDistanceMatrix(
    new GoogleDistanceMatrix(claveGoogle),
    new HaversineDistanceMatrix(25),
);
const matriz = new CachedDistanceMatrix(matrizBase, new MemoryDistanceCache());
const geometria = new FallbackGeometry([
    new GoogleRoutesGeometry(claveGoogle),
    new OsrmGeometry(),
]);
const resolverRuta = createRouteResolver(client);
const internalSecret = Deno.env.get("MIKARGA_INTERNAL_SECRET");

async function getRoute(identificador: string): Promise<RouteData | null> {
    const resuelta = await resolverRuta(identificador);
    if (resuelta === null) {
        return null;
    }
    const routeId = resuelta.id;
    const { data: ruta, error: errorRuta } = await client
        .from("routes")
        .select("id, version, status")
        .eq("id", routeId)
        .maybeSingle();
    if (errorRuta !== null || ruta === null) {
        return null;
    }
    const { data: paradas, error: errorParadas } = await client
        .from("route_stops")
        .select("id, seq, status, eta, store_id")
        .eq("route_id", routeId)
        .order("seq", { ascending: true });
    if (errorParadas !== null || paradas === null) {
        return null;
    }
    const idsTienda = [
        ...new Set(
            paradas
                .map((parada) => parada.store_id)
                .filter((id): id is string => typeof id === "string"),
        ),
    ];
    const coordenadas = new Map<string, Coordinate>();
    if (idsTienda.length > 0) {
        const { data: tiendas, error: errorTiendas } = await client
            .from("stores")
            .select("id, lat, lng")
            .in("id", idsTienda);
        if (errorTiendas === null && tiendas !== null) {
            for (const tienda of tiendas) {
                if (
                    typeof tienda.id === "string" &&
                    typeof tienda.lat === "number" &&
                    typeof tienda.lng === "number"
                ) {
                    coordenadas.set(tienda.id, { lat: tienda.lat, lng: tienda.lng });
                }
            }
        }
    }
    return {
        id: String(ruta.id),
        version: Number(ruta.version),
        status: String(ruta.status),
        plant: PLANTA,
        stops: paradas.map((parada, indice) => {
            const storeId = typeof parada.store_id === "string" ? parada.store_id : "";
            return {
                id: String(parada.id),
                establishmentId: storeId,
                coordinate: coordenadas.get(storeId) ?? PLANTA,
                status: typeof parada.status === "string" ? parada.status : "pending",
                seq: Number(parada.seq ?? indice + 1),
                etaSeconds: 0,
            };
        }),
    };
}

async function isRouteOwner(identificador: string, uid: string): Promise<boolean> {
    const resuelta = await resolverRuta(identificador);
    return resuelta !== null && resuelta.driverId === uid;
}

async function saveRecalculation(
    identificador: string,
    version: number,
    stops: readonly PlannedStop[],
    totalKm: number,
    reason: string,
    calcMs: number,
): Promise<void> {
    const resuelta = await resolverRuta(identificador);
    if (resuelta === null) {
        throw new Error("No se pudo resolver la ruta para guardar el recalculo.");
    }
    const horaSalida = Date.now();
    const paradas = stops.map((parada) => ({
        id: parada.id,
        seq: parada.seq,
        eta: new Date(horaSalida + parada.etaSeconds * 1_000).toISOString(),
    }));
    const { error } = await client.rpc("b3_apply_recalculation", {
        p_route_id: resuelta.id,
        p_expected_version: version - 1,
        p_total_km: totalKm,
        p_stops: paradas,
        p_reason: reason,
        p_calc_ms: calcMs,
    });
    if (error !== null) {
        throw new Error(error.message);
    }
}

const handler = createRoutesHandler({
    verifyToken: verificarToken,
    lookupAccount: buscarCuenta,
    matrix: matriz,
    geometry: geometria,
    getRoute,
    isRouteOwner,
    saveRecalculation,
    now: () => Date.now(),
    internalSecret,
});

Deno.serve(handler);
