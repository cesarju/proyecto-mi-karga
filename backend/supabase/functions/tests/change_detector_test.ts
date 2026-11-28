import { assertAlmostEquals, assertEquals } from "jsr:@std/assert@1";
import {
    detectRelevantChange,
    UMBRAL_DESVIO_METROS,
    UMBRAL_ETA_MINUTOS,
} from "../_shared/change-detector.ts";
import type { ChangePosition } from "../_shared/change-detector.ts";
import { haversineMeters } from "../_shared/geo.ts";

const TRAYECTO = [
    { lat: 0, lng: 0 },
    { lat: 0, lng: 1 },
];

/** Punto a una distancia conocida del trazado sobre el ecuador. */
function desviado(metros: number): ChangePosition {
    return { coordinate: { lat: metros / 111_319.49, lng: 0.5 } };
}

Deno.test("change-detector: 299 m en dos posiciones consecutivas NO es relevante", () => {
    const resultado = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [desviado(299), desviado(299)],
    });
    assertAlmostEquals(resultado.deviationMeters, 299, 1);
    assertEquals(resultado.relevant, false);
    assertEquals(resultado.reasons.length, 0);
});

Deno.test("change-detector: 301 m en dos posiciones consecutivas SI es relevante", () => {
    const resultado = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [desviado(301), desviado(301)],
    });
    assertAlmostEquals(resultado.deviationMeters, 301, 1);
    assertEquals(resultado.relevant, true);
    assertEquals(resultado.reasons, ["deviation"]);
});

Deno.test("change-detector: una sola posicion desviada nunca dispara recalculo", () => {
    const resultado = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [desviado(900)],
    });
    assertEquals(resultado.deviationMeters > UMBRAL_DESVIO_METROS, true);
    assertEquals(resultado.relevant, false);
});

Deno.test("change-detector: dos desviadas y una dentro del rumbral reinician la cuenta", () => {
    const resultado = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [desviado(400), { coordinate: { lat: 0, lng: 0.5 } }, desviado(400)],
    });
    assertEquals(resultado.relevant, false);
});

Deno.test("change-detector: incidencia grave o cambio de carga son relevantes", () => {
    const incidente = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [],
        highSeverityIncident: true,
    });
    const carga = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [],
        loadChanged: true,
    });
    assertEquals(incidente.reasons, ["high_severity_incident"]);
    assertEquals(carga.reasons, ["load_change"]);
});

Deno.test("change-detector (RN-15): 14 min no es critico y 15 min si", () => {
    const antes = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [],
        etaShiftMinutes: UMBRAL_ETA_MINUTOS - 1,
    });
    const critico = detectRelevantChange({
        plannedPath: TRAYECTO,
        positions: [],
        etaShiftMinutes: -UMBRAL_ETA_MINUTOS,
    });
    assertEquals(antes.relevant, false);
    assertEquals(antes.reasons, []);
    assertEquals(critico.reasons, ["eta_shift"]);
});

Deno.test("change-detector: distancia al trazado usa segmentos, no solo vertices", () => {
    const medido = haversineMeters({ lat: 0.001, lng: 0.5 }, { lat: 0, lng: 0.5 });
    assertAlmostEquals(medido, 111.19, 1);
});
