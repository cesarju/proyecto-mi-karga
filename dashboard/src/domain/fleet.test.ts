import { describe, expect, it } from 'vitest'

import { makeDriver } from '../test/fixtures'
import { formatPositionAge, STALE_AFTER_MS, toFleetViews } from './fleet'

const NOW = Date.parse('2026-01-01T10:03:00.000Z')

describe('transformación de flota', () => {
  it('marca como desactualizadas posiciones de más de 2 minutos', () => {
    const fresh = makeDriver({ driverId: 'a', recordedAt: '2026-01-01T10:02:00Z' })
    const stale = makeDriver({
      driverId: 'b',
      driverName: 'Ana',
      recordedAt: '2026-01-01T09:59:00Z',
    })

    const views = toFleetViews([stale, fresh], NOW)

    expect(views.find((view) => view.driverId === 'a')?.stale).toBe(false)
    expect(views.find((view) => view.driverId === 'b')?.stale).toBe(true)
    expect(STALE_AFTER_MS).toBe(120000)
    expect(views.map((view) => view.driverName)).toEqual(['Ana', 'Juan Choque'])
  })

  it('considera desactualizada una fecha invalida', () => {
    const view = toFleetViews([makeDriver({ recordedAt: 'no-es-fecha' })], NOW)[0]
    expect(view?.stale).toBe(true)
    expect(view?.ageMs).toBeNull()
    expect(formatPositionAge(view!)).toBe('Fecha desconocida')
  })

  it('respeta el limite configurado y formatea la antiguedad', () => {
    const driver = makeDriver({ recordedAt: '2026-01-01T09:58:00Z' })
    const [view] = toFleetViews([driver], NOW, 10 * 60 * 1000)
    expect(view?.stale).toBe(false)
    expect(formatPositionAge(view!)).toContain('5 min')
  })
})
