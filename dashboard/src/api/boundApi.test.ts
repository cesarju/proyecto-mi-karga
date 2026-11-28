import { describe, expect, it, vi } from 'vitest'

import { makeSession } from '../test/fixtures'
import { bindDashboardApi } from './boundApi'
import type { DashboardApi } from './dashboardApi'
import { ApiError } from './errors'

function makeApi(overrides: Partial<DashboardApi> = {}): DashboardApi {
  return {
    session: vi.fn(async () => makeSession()),
    fleet: vi.fn(async () => ({
      drivers: [],
      totals: { active: 0, available: 0, outOfService: 0 },
    })),
    deliveries: vi.fn(async () => []),
    deliveryDetail: vi.fn(async () => null),
    reportSummary: vi.fn(async () => ({
      total: 0,
      completed: 0,
      pending: 0,
      partial: 0,
      failed: 0,
      distanceKm: 0,
      durationMinutes: 0,
      onTime: 0,
      late: 0,
    })),
    reportPeriods: vi.fn(async () => []),
    driverPerformance: vi.fn(async () => []),
    ...overrides,
  }
}

describe('API enlazada a la sesion', () => {
  it('inyecta el token Firebase en cada metodo', async () => {
    const api = makeApi()
    const getToken = vi.fn(async () => 'token-firebase')
    const bound = bindDashboardApi(api, getToken)

    await bound.session()
    await bound.fleet()
    await bound.deliveries({ from: '2026-01-01' })
    await bound.deliveryDetail('delivery-1')
    await bound.reportSummary('2026-01-01', '2026-01-31')
    await bound.reportPeriods('2026-01-01', '2026-01-31', 'week')
    await bound.driverPerformance('2026-01-01', '2026-01-31')

    expect(getToken).toHaveBeenCalledTimes(7)
    expect(api.fleet).toHaveBeenCalledWith('token-firebase')
    expect(api.deliveries).toHaveBeenCalledWith('token-firebase', {
      from: '2026-01-01',
    })
    expect(api.reportPeriods).toHaveBeenCalledWith(
      'token-firebase',
      '2026-01-01',
      '2026-01-31',
      'week',
    )
  })

  it('notifica fallos de autenticacion', async () => {
    const api = makeApi({
      fleet: vi.fn(async () => {
        throw new ApiError('UNAUTHENTICATED', 'Token vencido')
      }),
    })
    const onAuthFailure = vi.fn()

    await expect(
      bindDashboardApi(api, async () => 'token', onAuthFailure).fleet(),
    ).rejects.toBeInstanceOf(ApiError)
    expect(onAuthFailure).toHaveBeenCalledWith(
      expect.objectContaining({ code: 'UNAUTHENTICATED' }),
    )
  })
})
