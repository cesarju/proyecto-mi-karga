import { describe, expect, it } from 'vitest'

import { makePeriod, makeSummary } from '../test/fixtures'
import {
  aggregatePeriods,
  completionRate,
  formatDuration,
  lastNDays,
  statusSlices,
  toDateInputValue,
} from './reports'

describe('agregación de reportes', () => {
  it('suma totales de todos los períodos', () => {
    const totals = aggregatePeriods([
      makePeriod(),
      makePeriod({ period: '2026-01-02', total: 2, completed: 1, distanceKm: 3.5 }),
    ])
    expect(totals).toEqual({
      total: 6,
      completed: 4,
      pending: 2,
      partial: 0,
      failed: 0,
      distanceKm: 16,
      durationMinutes: 120,
    })
  })

  it('calcula porcentajes y duraciones', () => {
    expect(completionRate(3, 4)).toBe(75)
    expect(completionRate(0, 0)).toBe(0)
    expect(formatDuration(185)).toBe('3 h 5 min')
    expect(formatDuration(45)).toBe('45 min')
  })

  it('extrae cortes de estado desde el resumen', () => {
    expect(statusSlices(makeSummary()).map((slice) => slice.value)).toEqual([7, 1, 1, 1])
  })

  it('compone rangos de fechas para el selector', () => {
    const today = new Date('2026-01-10T12:00:00Z')
    expect(toDateInputValue(today)).toBe('2026-01-10')
    expect(lastNDays(7, today)).toEqual({
      from: '2026-01-04',
      to: '2026-01-10',
    })
  })
})
