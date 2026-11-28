import { describe, expect, it, vi } from 'vitest'

import type { ApiClient } from './client'
import { createDashboardApi } from './dashboardApi'
import { ApiError } from './errors'

function clientReturning(data: unknown): {
  client: ApiClient
  call: ReturnType<typeof vi.fn>
} {
  const call = vi.fn(async () => data)
  return { client: { call }, call }
}

const rawFleet = {
  drivers: [
    {
      driverId: 'd1',
      driverName: 'Juan',
      vehicleId: 'v1',
      plate: '1234-ABC',
      loadId: 'l1',
      routeId: 'r1',
      version: 2,
      lat: -16.5,
      lng: -68.1,
      speed: null,
      recordedAt: '2026-01-01T10:00:00Z',
      nextStopId: 's1',
      nextStoreName: 'Central',
      eta: null,
    },
  ],
  totals: { active: 1, available: 2, outOfService: 3 },
}

const rawDelivery = {
  id: 'del-1',
  status: 'completed',
  storeName: 'Central',
  driverName: 'Juan',
  loadId: 'l1',
  routeId: 'r1',
  seq: null,
  eta: null,
  createdAt: null,
  evidenceUrl: null,
  signatureUrl: null,
  receivedBy: null,
}

const rawDetail = {
  ...rawDelivery,
  status: 'partial',
  items: [{ productName: 'Leche', qtyDelivered: 2, qtyPending: 1 }],
  incidents: [
    {
      type: 'Daño',
      severity: 'medio',
      description: 'Envase roto',
      createdAt: '2026-01-01T10:00:00Z',
    },
  ],
}

const rawSummary = {
  total: 4,
  completed: 2,
  pending: 1,
  partial: 1,
  failed: 0,
  distanceKm: 10.5,
  durationMinutes: 90,
  onTime: 3,
  late: 1,
}

const rawPeriod = {
  period: '2026-01-01',
  total: 4,
  completed: 2,
  pending: 1,
  partial: 1,
  failed: 0,
  distanceKm: 10.5,
  durationMinutes: 90,
}

const rawDriver = {
  driverId: 'd1',
  driverName: 'Juan',
  total: 4,
  completed: 2,
  partial: 1,
  failed: 1,
  distanceKm: 10.5,
  durationMinutes: 90,
  highIncidents: 1,
  completionRate: 50,
}

describe('API tipada del dashboard', () => {
  it('parsea session y rechaza respuestas mal formadas', async () => {
    const api = createDashboardApi(
      clientReturning({
        uid: 'uid-1',
        role: 'admin',
        name: 'Ana',
        active: true,
      }).client,
    )
    await expect(api.session('token')).resolves.toEqual({
      uid: 'uid-1',
      role: 'admin',
      name: 'Ana',
      active: true,
    })

    const invalid = createDashboardApi(
      clientReturning({ uid: 'uid-1', role: 'admin', name: 'Ana', active: 'si' }).client,
    )
    await expect(invalid.session('token')).rejects.toBeInstanceOf(ApiError)
  })

  it('parsea flota, entregas y detalle', async () => {
    const fleetApi = createDashboardApi(clientReturning(rawFleet).client)
    const fleet = await fleetApi.fleet('token')
    expect(fleet.totals.outOfService).toBe(3)
    expect(fleet.drivers[0]?.speed).toBeNull()

    const deliveriesApi = createDashboardApi(
      clientReturning({ deliveries: [rawDelivery] }).client,
    )
    const deliveries = await deliveriesApi.deliveries('token', {})
    expect(deliveries[0]?.status).toBe('completed')
    expect(deliveries[0]?.evidenceUrl).toBeNull()

    const detailApi = createDashboardApi(clientReturning({ delivery: rawDetail }).client)
    const detail = await detailApi.deliveryDetail('token', 'del-1')
    expect(detail?.items[0]?.productName).toBe('Leche')
    expect(detail?.incidents[0]?.severity).toBe('medio')

    const nullDetail = createDashboardApi(clientReturning({ delivery: null }).client)
    await expect(nullDetail.deliveryDetail('token', 'x')).resolves.toBeNull()
  })

  it('parsea reportes y desempeño', async () => {
    const api = createDashboardApi(
      clientReturning({
        summary: rawSummary,
        periods: [rawPeriod],
        drivers: [rawDriver],
      }).client,
    )
    await expect(api.reportSummary('token', 'a', 'b')).resolves.toMatchObject({
      total: 4,
      distanceKm: 10.5,
    })
    await expect(api.reportPeriods('token', 'a', 'b', 'day')).resolves.toHaveLength(1)
    await expect(api.driverPerformance('token', 'a', 'b')).resolves.toMatchObject([
      { completionRate: 50 },
    ])
  })

  it('envia solo los filtros definidos', async () => {
    const { client, call } = clientReturning({ deliveries: [] })
    await createDashboardApi(client).deliveries('token', {
      from: '2026-01-01',
      status: 'pending',
    })
    expect(call).toHaveBeenCalledWith(
      { action: 'deliveries', from: '2026-01-01', status: 'pending' },
      'token',
    )
  })
})
