import { describe, expect, it } from 'vitest'

import { makeDelivery } from '../test/fixtures'
import {
  EMPTY_DELIVERY_FILTERS,
  filterDeliveries,
  statusLabel,
  uniqueSorted,
} from './deliveries'

const rows = [
  makeDelivery({
    id: 'a',
    storeName: 'Central',
    driverName: 'Juan',
    status: 'completed',
    createdAt: '2026-01-05T10:00:00Z',
  }),
  makeDelivery({
    id: 'b',
    storeName: 'Norte',
    driverName: 'Ana',
    status: 'pending',
    createdAt: '2026-01-10T10:00:00Z',
  }),
  makeDelivery({
    id: 'c',
    storeName: 'Central',
    driverName: 'Ana',
    status: 'failed',
    createdAt: null,
  }),
]

describe('filtrado de entregas', () => {
  it('filtra por rango de fechas, estado, tienda y conductor', () => {
    const result = filterDeliveries(rows, {
      ...EMPTY_DELIVERY_FILTERS,
      from: '2026-01-01',
      to: '2026-01-07',
      status: 'completed',
      storeName: 'central',
      driverName: 'juan',
    })
    expect(result.map((row) => row.id)).toEqual(['a'])
  })

  it('excluye filas sin fecha cuando hay filtro de fechas', () => {
    const byStatus = filterDeliveries(rows, {
      ...EMPTY_DELIVERY_FILTERS,
      status: 'failed',
    })
    expect(byStatus.map((row) => row.id)).toEqual(['c'])

    const byDate = filterDeliveries(rows, {
      ...EMPTY_DELIVERY_FILTERS,
      from: '2026-01-01',
      status: 'failed',
    })
    expect(byDate).toEqual([])
  })

  it('devuelve lista vacia cuando nada coincide', () => {
    expect(
      filterDeliveries(rows, {
        ...EMPTY_DELIVERY_FILTERS,
        storeName: 'Inexistente',
      }),
    ).toEqual([])
    expect(filterDeliveries([], EMPTY_DELIVERY_FILTERS)).toEqual([])
  })

  it('deriva opciones unicas y ordenadas desde las filas', () => {
    expect(uniqueSorted(rows.map((row) => row.storeName))).toEqual(['Central', 'Norte'])
    expect(statusLabel('partial')).toBe('Parcial')
  })
})
