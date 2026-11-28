/** Geometria basica compartida por el motor de rutas. */

/** Coordenada en grados decimales (latitud, longitud). */
export interface Coordinate {
    lat: number;
    lng: number;
}

export const EARTH_RADIUS_METERS = 6_371_000;

/** Distancia Haversine en metros entre dos coordenadas. */
export function haversineMeters(origen: Coordinate, destino: Coordinate): number {
    const aRad = (origen.lat * Math.PI) / 180;
    const bRad = (destino.lat * Math.PI) / 180;
    const deltaLat = bRad - aRad;
    const deltaLng = ((destino.lng - origen.lng) * Math.PI) / 180;
    const senoLat = Math.sin(deltaLat / 2);
    const senoLng = Math.sin(deltaLng / 2);
    const h = senoLat * senoLat +
        Math.cos(aRad) * Math.cos(bRad) * senoLng * senoLng;
    return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1, Math.sqrt(h)));
}

/** Distancia minima desde un punto a un trazado de varios segmentos. */
export function distanceToPolyline(punto: Coordinate, trazado: readonly Coordinate[]): number {
    if (trazado.length === 0) {
        return Number.POSITIVE_INFINITY;
    }
    if (trazado.length === 1) {
        const unico = trazado[0];
        return unico === undefined ? Number.POSITIVE_INFINITY : haversineMeters(punto, unico);
    }
    let minima = Number.POSITIVE_INFINITY;
    for (let indice = 0; indice < trazado.length - 1; indice += 1) {
        const desde = trazado[indice];
        const hasta = trazado[indice + 1];
        if (desde === undefined || hasta === undefined) {
            continue;
        }
        minima = Math.min(minima, distanciaASegmento(punto, desde, hasta));
    }
    return minima;
}

/** Aproximacion de la distancia punto-segmento en metros. */
function distanciaASegmento(
    punto: Coordinate,
    desde: Coordinate,
    hasta: Coordinate,
): number {
    const longitudSegmento = haversineMeters(desde, hasta);
    if (longitudSegmento === 0) {
        return haversineMeters(punto, desde);
    }
    const totalLat = hasta.lat - desde.lat;
    const totalLng = hasta.lng - desde.lng;
    const denominador = totalLat * totalLat + totalLng * totalLng;
    if (denominador === 0) {
        return haversineMeters(punto, desde);
    }
    const bruto = ((punto.lat - desde.lat) * totalLat + (punto.lng - desde.lng) * totalLng) /
        denominador;
    const factor = Math.max(0, Math.min(1, bruto));
    return haversineMeters(punto, {
        lat: desde.lat + factor * totalLat,
        lng: desde.lng + factor * totalLng,
    });
}
