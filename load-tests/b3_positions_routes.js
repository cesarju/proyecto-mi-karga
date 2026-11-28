/**
 * MiKarga FASE B3 - Prueba de carga con k6.
 *
 * 200 vehiculos envian posiciones cada 30 s y disparan recalculos de ruta.
 * El objetivo de p95 para /routes/recalculate es <= 5000 ms.
 *
 * Uso:
 *   k6 run -e BASE_URL=https://<project>.supabase.co/functions/v1 \
 *     -e TOKEN=<firebase-id-token> load-tests/b3_positions_routes.js
 */

import http from "k6/http";
import { check, sleep } from "k6";
import { Rate, Trend } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://localhost:54321/functions/v1";
const TOKEN = __ENV.TOKEN || "";
const ROUTE_ID = __ENV.ROUTE_ID || "70000000-0000-4000-8000-000000000031";
const INTERVALO_SEGUNDOS = Number(__ENV.GPS_INTERVAL_SECONDS || 30);

const errores = new Rate("errors");
const recalculo = new Trend("recalc_ms", true);
const sincronizacion = new Trend("positions_ms", true);

export const options = {
    scenarios: {
        gps_y_rutas: {
            executor: "constant-vus",
            vus: 200,
            duration: __ENV.DURATION || "2m",
        },
    },
    thresholds: {
        http_req_failed: ["rate<0.01"],
        http_req_duration: ["p(95)<5000"],
        recalc_ms: ["p(95)<5000"],
        errors: ["rate<0.01"],
    },
};

function uuid() {
    return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (caracter) => {
        const aleatorio = (Math.random() * 16) | 0;
        const valor = caracter === "x" ? aleatorio : (aleatorio & 0x3) | 0x8;
        return valor.toString(16);
    });
}

function headers() {
    return {
        "Content-Type": "application/json",
        Authorization: `Bearer ${TOKEN}`,
        apikey: __ENV.ANON_KEY || "",
    };
}

export default function () {
    const lat = -16.4897 + (Math.random() - 0.5) * 0.02;
    const lng = -68.1193 + (Math.random() - 0.5) * 0.02;
    const registrada = new Date().toISOString();
    const lote = Array.from({ length: 2 }, () => ({
        client_id: uuid(),
        route_id: ROUTE_ID,
        lat,
        lng,
        speed: 18.5,
        recorded_at: registrada,
    }));

    const respuestaPosiciones = http.post(
        `${BASE_URL}/positions`,
        JSON.stringify({ positions: lote }),
        { headers: headers(), tags: { endpoint: "positions" } },
    );
    sincronizacion.add(respuestaPosiciones.timings.duration);
    const okPosiciones = check(respuestaPosiciones, {
        "positions 200": (response) => response.status === 200,
        "positions sin duplicados nuevos": (response) => {
            const cuerpo = JSON.parse(response.body);
            return cuerpo.duplicates === 0 && cuerpo.saved === 2;
        },
    });
    errores.add(!okPosiciones);

    // Dos lecturas consecutivas fuera de la ruta disparan el recalculo.
    const desviada = { lat: lat + 0.005, lng: lng + 0.005 };
    const respuestaRecalculo = http.post(
        `${BASE_URL}/routes/recalculate`,
        JSON.stringify({
            route_id: ROUTE_ID,
            position: desviada,
            positions: [desviada, desviada],
        }),
        { headers: headers(), tags: { endpoint: "routes/recalculate" } },
    );
    recalculo.add(respuestaRecalculo.timings.duration);
    const cuerpo = JSON.parse(respuestaRecalculo.body);
    const okRecalculo = check(respuestaRecalculo, {
        "recalculate 200": (response) => response.status === 200,
        "recalculate p95 <= 5s": (response) => response.timings.duration <= 5_000,
        "calc_ms reportado": () => typeof cuerpo.calcMs === "number",
    });
    errores.add(!okRecalculo);

    sleep(INTERVALO_SEGUNDOS);
}
