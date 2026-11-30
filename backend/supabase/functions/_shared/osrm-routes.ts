/** Geometria vial de OSRM (OpenStreetMap), sin clave ni facturacion. */

import type { Coordinate } from "./geo.ts";
import type { GeometryProvider, RouteGeometry } from "./google-routes.ts";

interface OsrmResponse {
    code?: string;
    routes?: Array<{
        geometry?: { coordinates?: Array<[number, number]> };
        distance?: number;
        duration?: number;
    }>;
}

const BASE_URL = "https://router.project-osrm.org/route/v1/driving";

/** Cliente del servicio publico de OSRM; devuelve null si no hay ruta util. */
export class OsrmGeometry implements GeometryProvider {
    private ultimoDiagnostico: string | null = null;

    constructor(
        private readonly fetchImpl: typeof fetch = fetch,
        private readonly timeoutMs: number = 4_500,
    ) {}

    diagnostico(): string | null {
        return this.ultimoDiagnostico;
    }

    source(): string {
        return "osrm_demo";
    }

    async compute(
        origin: Coordinate,
        waypoints: readonly Coordinate[],
    ): Promise<RouteGeometry | null> {
        this.ultimoDiagnostico = null;
        const destino = waypoints[waypoints.length - 1];
        if (destino === undefined) {
            this.ultimoDiagnostico = "sin_destino";
            return null;
        }
        const puntos = [origin, ...waypoints];
        const coordenadas = puntos
            .map((punto) => `${punto.lng.toFixed(6)},${punto.lat.toFixed(6)}`)
            .join(";");
        const url = `${BASE_URL}/${coordenadas}?overview=full&geometries=geojson`;
        try {
            const respuesta = await this.fetchImpl(url, {
                headers: { Accept: "application/json" },
                signal: AbortSignal.timeout(this.timeoutMs),
            });
            if (!respuesta.ok) {
                this.ultimoDiagnostico = `osrm_http_${respuesta.status}`;
                return null;
            }
            const datos = (await respuesta.json()) as OsrmResponse;
            if (datos.code !== "Ok") {
                this.ultimoDiagnostico = `osrm_code_${datos.code ?? "desconocido"}`;
                return null;
            }
            const ruta = datos.routes?.[0];
            const crudos = ruta?.geometry?.coordinates;
            if (!Array.isArray(crudos) || crudos.length < 2) {
                this.ultimoDiagnostico = "osrm_sin_geometria";
                return null;
            }
            const points = crudos
                .filter((par) => Array.isArray(par) && par.length >= 2)
                .map((par) => ({ lat: Number(par[1]), lng: Number(par[0]) }))
                .filter((punto) => Number.isFinite(punto.lat) && Number.isFinite(punto.lng));
            if (points.length < 2) {
                this.ultimoDiagnostico = "osrm_geometria_invalida";
                return null;
            }
            return {
                points,
                encodedPolyline: "",
                distanceMeters: Number(ruta?.distance ?? 0),
                durationSeconds: Number.isFinite(Number(ruta?.duration))
                    ? Number(ruta?.duration)
                    : 0,
            };
        } catch {
            this.ultimoDiagnostico = "osrm_error_de_red_o_timeout";
            return null;
        }
    }
}
