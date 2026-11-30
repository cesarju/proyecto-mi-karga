/** Prueba proveedores de geometria en orden y conserva el ultimo diagnostico. */

import type { Coordinate } from "./geo.ts";
import type { GeometryProvider, RouteGeometry } from "./google-routes.ts";

export class FallbackGeometry implements GeometryProvider {
    private ultimoDiagnostico: string | null = null;
    private ultimaFuente: string | null = null;

    constructor(private readonly proveedores: readonly GeometryProvider[]) {}

    diagnostico(): string | null {
        return this.ultimoDiagnostico;
    }

    source(): string {
        return this.ultimaFuente ?? "desconocida";
    }

    async compute(
        origin: Coordinate,
        waypoints: readonly Coordinate[],
    ): Promise<RouteGeometry | null> {
        const motivos: string[] = [];
        for (const proveedor of this.proveedores) {
            const resultado = await proveedor.compute(origin, waypoints);
            if (resultado !== null) {
                this.ultimaFuente = proveedor.source?.() ?? "desconocida";
                this.ultimoDiagnostico = null;
                return resultado;
            }
            const motivo = proveedor.diagnostico?.();
            if (motivo !== undefined && motivo !== null) {
                motivos.push(motivo);
            }
        }
        this.ultimaFuente = null;
        this.ultimoDiagnostico = motivos.join(" | ") || "sin_proveedores";
        return null;
    }
}
