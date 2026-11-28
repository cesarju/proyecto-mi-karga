import type { FleetDriver } from '../api/types'

export const STALE_AFTER_MS = 2 * 60 * 1000

export interface FleetDriverView extends FleetDriver {
  stale: boolean
  ageMs: number | null
}

export function toFleetViews(
  drivers: readonly FleetDriver[],
  nowMs: number = Date.now(),
  staleAfterMs: number = STALE_AFTER_MS,
): FleetDriverView[] {
  return drivers
    .map((driver) => {
      const recordedMs = Date.parse(driver.recordedAt)
      const valid = Number.isFinite(recordedMs)
      const ageMs = valid ? nowMs - recordedMs : null
      return {
        ...driver,
        ageMs,
        stale: !valid || ageMs === null || ageMs > staleAfterMs,
      }
    })
    .sort((a, b) => a.driverName.localeCompare(b.driverName, 'es'))
}

export function formatPositionAge(view: FleetDriverView): string {
  if (view.ageMs === null) return 'Fecha desconocida'
  const minutes = Math.max(0, Math.floor(view.ageMs / 60000))
  if (minutes < 1) return 'Hace menos de 1 min'
  return `Hace ${minutes} min`
}
