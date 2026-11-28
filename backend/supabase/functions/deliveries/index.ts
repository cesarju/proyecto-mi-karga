/** Edge Function `deliveries`: configura dependencias reales para FASE B4. */

import { createAccountLookup } from "../_shared/accounts.ts";
import { createFirebaseTokenVerifier } from "../_shared/firebase.ts";
import { createRouteResolver } from "../_shared/route-resolution.ts";
import { createServiceClient } from "../_shared/supabase.ts";
import type { Role } from "../_shared/validation.ts";
import { createDeliveriesHandler } from "./handler.ts";
import type { DeliveryRow, RecalculationResult, RpcResult } from "./handler.ts";

const client = createServiceClient();
const verificarToken = createFirebaseTokenVerifier(Deno.env.get("FIREBASE_PROJECT_ID") ?? "");
const buscarCuenta = createAccountLookup(client);
const resolverRuta = createRouteResolver(client);

const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const internalSecret = Deno.env.get("MIKARGA_INTERNAL_SECRET") ?? "";
const FIRMA_SEGUNDOS = 3600;

function comoRegistro(valor: unknown): Record<string, unknown> | null {
    return typeof valor === "object" && valor !== null && !Array.isArray(valor)
        ? valor as Record<string, unknown>
        : null;
}

function comoTexto(valor: unknown): string | null {
    return typeof valor === "string" ? valor : null;
}

async function storeIdFor(uid: string): Promise<string | null> {
    const { data } = await client.from("users")
        .select("store_id")
        .eq("id", uid)
        .maybeSingle();
    return comoTexto(comoRegistro(data)?.store_id);
}

const handler = createDeliveriesHandler({
    verifyToken: verificarToken,
    lookupAccount: buscarCuenta,
    async rpc(name, args): Promise<RpcResult> {
        const { data, error } = await client.rpc(name, args);
        return { data, error: error === null ? null : { message: error.message } };
    },
    storeIdFor,
    async driverOwnsLoad(uid, loadId): Promise<boolean> {
        const resuelta = await resolverRuta(loadId);
        return resuelta !== null && resuelta.driverId === uid;
    },
    async history(role: Role, uid: string, loadId: string | null): Promise<DeliveryRow[]> {
        let stopIds: string[] | null = null;
        if (loadId !== null) {
            const resuelta = await resolverRuta(loadId);
            if (resuelta === null) {
                return [];
            }
            const { data: stops } = await client.from("route_stops")
                .select("id")
                .eq("route_id", resuelta.id);
            stopIds = (stops ?? [])
                .map((fila) => comoTexto(comoRegistro(fila)?.id))
                .filter((id): id is string => id !== null);
        }

        let consulta = client.from("deliveries").select(
            "id,status,evidence_path,signature_path,received_by,created_at,route_stop_id," +
                "route_stops(store_id,seq,eta,routes(load_id,external_id,loads(driver_id,external_id)))",
        );
        if (stopIds !== null) {
            consulta = consulta.in("route_stop_id", stopIds);
        }
        if (role === "store") {
            const storeId = await storeIdFor(uid);
            if (storeId === null) {
                return [];
            }
            consulta = consulta.eq("route_stops.store_id", storeId);
        }
        const { data, error } = await consulta;
        if (error !== null) {
            throw new Error(error.message);
        }
        const filas = (data ?? []).map((cruda): DeliveryRow => {
            const fila = comoRegistro(cruda) ?? {};
            const stop = comoRegistro(fila.route_stops) ?? {};
            const ruta = comoRegistro(stop.routes) ?? {};
            const carga = comoRegistro(ruta.loads) ?? {};
            return {
                id: comoTexto(fila.id) ?? "",
                status: comoTexto(fila.status) ?? "",
                evidence_path: comoTexto(fila.evidence_path),
                signature_path: comoTexto(fila.signature_path),
                received_by: comoTexto(fila.received_by),
                created_at: comoTexto(fila.created_at) ?? "",
                route_stop_id: comoTexto(fila.route_stop_id) ?? "",
                load_id: comoTexto(ruta.load_id),
                load_external_id: comoTexto(carga.external_id),
                store_id: comoTexto(stop.store_id),
                seq: typeof stop.seq === "number" ? stop.seq : null,
                eta: comoTexto(stop.eta),
            };
        });
        return filas;
    },
    async signedUrl(path): Promise<string> {
        const { data, error } = await client.storage
            .from("evidences")
            .createSignedUrl(path, FIRMA_SEGUNDOS);
        if (error !== null) {
            throw new Error(error.message);
        }
        return data.signedUrl;
    },
    async recalculate(input): Promise<RecalculationResult> {
        const respuesta = await fetch(`${supabaseUrl}/functions/v1/routes/recalculate`, {
            method: "POST",
            headers: {
                "Authorization": `Bearer ${serviceRoleKey}`,
                "Content-Type": "application/json",
                "x-mikarga-internal": internalSecret,
            },
            body: JSON.stringify({
                route_id: input.routeId,
                position: input.position,
                high_severity_incident: input.highSeverityIncident,
            }),
        });
        const texto = await respuesta.text();
        if (!respuesta.ok) {
            throw new Error(`recalculate ${respuesta.status}: ${texto.slice(0, 200)}`);
        }
        const datos = comoRegistro(JSON.parse(texto)) ?? {};
        return {
            recalculated: datos.recalculated === true,
            version: typeof datos.version === "number" ? datos.version : 0,
            reason: comoTexto(datos.reason),
            calcMs: typeof datos.calcMs === "number" ? datos.calcMs : undefined,
        };
    },
});

Deno.serve(handler);
