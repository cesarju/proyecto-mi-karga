import type { BoundDashboardApi } from '../api/boundApi'
import type {
  Delivery,
  DeliveryDetail,
  DriverPerformance,
  FleetDriver,
  ReportPeriod,
  ReportSummary,
  SessionInfo,
} from '../api/types'
import type { AuthContextValue } from '../auth/context'
import { isAuthorizedSession } from '../auth/roleGuard'

export function makeSession(overrides: Partial<SessionInfo> = {}): SessionInfo {
  return {
    uid: 'firebase-uid-1',
    role: 'logistics',
    name: 'Ana Pérez',
    active: true,
    ...overrides,
  }
}

export function makeDriver(overrides: Partial<FleetDriver> = {}): FleetDriver {
  return {
    driverId: 'driver-1',
    driverName: 'Juan Choque',
    vehicleId: 'vehicle-1',
    plate: '1234-ABC',
    loadId: 'load-1',
    routeId: 'route-1',
    version: 3,
    lat: -16.5,
    lng: -68.12,
    speed: 42,
    recordedAt: '2026-01-01T10:00:00.000Z',
    nextStopId: 'stop-1',
    nextStoreName: 'Tienda Central',
    eta: '10:30',
    ...overrides,
  }
}

export function makeDelivery(overrides: Partial<Delivery> = {}): Delivery {
  return {
    id: 'delivery-1',
    status: 'completed',
    storeName: 'Tienda Central',
    driverName: 'Juan Choque',
    loadId: 'load-1',
    routeId: 'route-1',
    seq: 1,
    eta: '10:30',
    createdAt: '2026-01-01T09:00:00.000Z',
    evidenceUrl: 'https://example.com/evidencia.jpg',
    signatureUrl: 'https://example.com/firma.png',
    receivedBy: 'María Rojo',
    ...overrides,
  }
}

export function makeDetail(overrides: Partial<DeliveryDetail> = {}): DeliveryDetail {
  return {
    id: 'delivery-1',
    status: 'partial',
    storeName: 'Tienda Central',
    driverName: 'Juan Choque',
    loadId: 'load-1',
    routeId: 'route-1',
    createdAt: '2026-01-01T09:00:00.000Z',
    receivedBy: 'María Rojo',
    evidenceUrl: 'https://example.com/evidencia.jpg',
    signatureUrl: 'https://example.com/firma.png',
    items: [
      { productName: 'Leche 1 L', qtyDelivered: 10, qtyPending: 2 },
      { productName: 'Yogur', qtyDelivered: 4, qtyPending: 0 },
    ],
    incidents: [
      {
        type: 'Falta de producto',
        severity: 'alto',
        description: 'Faltaron dos unidades',
        createdAt: '2026-01-01T10:00:00.000Z',
      },
    ],
    ...overrides,
  }
}

export function makeSummary(overrides: Partial<ReportSummary> = {}): ReportSummary {
  return {
    total: 10,
    completed: 7,
    pending: 1,
    partial: 1,
    failed: 1,
    distanceKm: 123.4,
    durationMinutes: 185,
    onTime: 8,
    late: 2,
    ...overrides,
  }
}

export function makePeriod(overrides: Partial<ReportPeriod> = {}): ReportPeriod {
  return {
    period: '2026-01-01',
    total: 4,
    completed: 3,
    pending: 1,
    partial: 0,
    failed: 0,
    distanceKm: 12.5,
    durationMinutes: 60,
    ...overrides,
  }
}

export function makeDriverPerformance(
  overrides: Partial<DriverPerformance> = {},
): DriverPerformance {
  return {
    driverId: 'driver-1',
    driverName: 'Juan Choque',
    total: 10,
    completed: 8,
    partial: 1,
    failed: 1,
    distanceKm: 45.5,
    durationMinutes: 320,
    highIncidents: 1,
    completionRate: 80,
    ...overrides,
  }
}

export function makeApi(overrides: Partial<BoundDashboardApi> = {}): BoundDashboardApi {
  return {
    session: async () => makeSession(),
    fleet: async () => ({
      drivers: [],
      totals: { active: 0, available: 0, outOfService: 0 },
    }),
    deliveries: async () => [],
    deliveryDetail: async () => null,
    reportSummary: async () => makeSummary(),
    reportPeriods: async () => [],
    driverPerformance: async () => [],
    ...overrides,
  }
}

export function makeAuthContext(
  overrides: Partial<AuthContextValue> = {},
): AuthContextValue {
  const session = makeSession()
  const profile = isAuthorizedSession(session) ? session : null
  return {
    status: 'ready',
    role: 'logistics',
    profile,
    error: null,
    denial: null,
    api: makeApi(),
    signIn: async () => undefined,
    signOut: async () => undefined,
    ...overrides,
  }
}
