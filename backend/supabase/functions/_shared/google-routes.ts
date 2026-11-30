/** Geometria vial de Google Routes API v2. La clave se inyecta desde la Edge Function. */

import type { Coordinate } from "./geo.ts";

export interface RouteGeometry {
    points: Coordinate[];
    encodedPolyline: string;
    distanceMeters: number;
    durationSeconds: number;
}

/** Proveedor de geometria vial; devuelve null cuando no hay resultado util. */
export interface GeometryProvider {
    compute(
        origin: Coordinate,
        waypoints: readonly Coordinate[],
    ): Promise<RouteGeometry | null>;
}

interface GoogleRoutesResponse {
    routes?: Array<{
        polyline?: { encodedPolyline?: string };
        distanceMeters?: number;
        duration?: string;
    }>;
}

const FIELD_MASK = "routes.polyline.encodedPolyline,routes.distanceMeters,routes.duration";

/**
 * Cliente de `routes.googleapis.com/directions/v2:computeRoutes`.
 * Nunca expone la clave: solo se usa en el servidor.
 */
export class GoogleRoutesGeometry implements GeometryProvider {
    constructor(
        private readonly apiKey: string,
        private readonly fetchImpl: typeof fetch = fetch,
        private readonly timeoutMs: number = 4_500,
    ) {}

    async compute(
        origin: Coordinate,
        waypoints: readonly Coordinate[],
    ): Promise<RouteGeometry | null> {
        if (this.apiKey.length === 0 || waypoints.length === 0) {
            return null;
        }
        const destination = waypoints[waypoints.length - 1];
        if (destination === undefined) {
            return null;
        }
        const intermediates = waypoints.slice(0, -1);
        const cuerpo: Record<string, unknown> = {
            origin: { location: { latLng: { latitude: origin.lat, longitude: origin.lng } } },
            destination: {
                location: { latLng: { latitude: destination.lat, longitude: destination.lng } },
            },
            travelMode: "DRIVE",
        };
        if (intermediates.length > 0) {
            cuerpo.intermediates = intermediates.map((punto) => ({
                location: { latLng: { latitude: punto.lat, longitude: punto.lng } },
            }));
        }
        try {
            const respuesta = await this.fetchImpl(
                "https://routes.googleapis.com/directions/v2:computeRoutes",
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json",
                        "X-Goog-Api-Key": this.apiKey,
                        "X-Goog-FieldMask": FIELD_MASK,
                    },
                    body: JSON.stringify(cuerpo),
                    signal: AbortSignal.timeout(this.timeoutMs),
                },
            );
            if (!respuesta.ok) {
                return null;
            }
            const datos = (await respuesta.json()) as GoogleRoutesResponse;
            const ruta = datos.routes?.[0];
            const encoded = ruta?.polyline?.encodedPolyline;
            if (typeof encoded !== "string" || encoded.length === 0) {
                return null;
            }
            const points = decodePolyline(encoded);
            if (points.length < 2) {
                return null;
            }
            const duracion = ruta?.duration;
            const segundos = typeof duracion === "string" ? Number(duracion.replace("s", "")) : 0;
            return {
                points,
                encodedPolyline: encoded,
                distanceMeters: ruta?.distanceMeters ?? 0,
                durationSeconds: Number.isFinite(segundos) ? segundos : 0,
            };
        } catch {
            return null;
        }
    }
}

/** Decodifica la polilinea comprimida de Google a pares lat/lng. */
export function decodePolyline(encoded: string): Coordinate[] {
    const puntos: Coordinate[] = [];
    let indice = 0;
    let latitud = 0;
    let longitud = 0;
    while (indice < encoded.length) {
        let latDelta = 0;
        let desplazamiento = 0;
        let byte = 0;
        do {
            if (indice >= encoded.length) {
                return puntos;
            }
            byte = encoded.charCodeAt(indice) - 63;
            indice += 1;
            latDelta |= (byte & 0x1f) << desplazamiento;
            desplazamiento += 5;
        } while (byte >= 0x20);
        latitud += (latDelta & 1) !== 0 ? ~(latDelta >> 1) : latDelta >> 1;

        let lngDelta = 0;
        desplazamiento = 0;
        do {
            if (indice >= encoded.length) {
                return puntos;
            }
            byte = encoded.charCodeAt(indice) - 63;
            indice += 1;
            lngDelta |= (byte & 0x1f) << desplazamiento;
            desplazamiento += 5;
        } while (byte >= 0x20);
        longitud += (lngDelta & 1) !== 0 ? ~(lngDelta >> 1) : lngDelta >> 1;

        puntos.push({ lat: latitud / 1e5, lng: longitud / 1e5 });
    }
    return puntos;
}
