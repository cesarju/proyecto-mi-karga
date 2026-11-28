import type { DashboardApi } from './dashboardApi'
import { ApiError, isAuthError } from './errors'
import type {
  Delivery,
  DeliveryDetail,
  DeliveryFilters,
  DriverPerformance,
  FleetResponse,
  ReportBucket,
  ReportPeriod,
  ReportSummary,
  SessionInfo,
} from './types'

export interface BoundDashboardApi {
  session(): Promise<SessionInfo>
  fleet(): Promise<FleetResponse>
  deliveries(filters?: DeliveryFilters): Promise<Delivery[]>
  deliveryDetail(id: string): Promise<DeliveryDetail | null>
  reportSummary(from: string, to: string): Promise<ReportSummary>
  reportPeriods(from: string, to: string, bucket: ReportBucket): Promise<ReportPeriod[]>
  driverPerformance(from: string, to: string): Promise<DriverPerformance[]>
}

export type TokenProvider = () => Promise<string>

/**
 * Las paginas usan esta interfaz sin conocer tokens. Es sustituible en pruebas.
 */
export function bindDashboardApi(
  api: DashboardApi,
  getToken: TokenProvider,
  onAuthFailure?: (error: ApiError) => void,
): BoundDashboardApi {
  async function call<T>(run: (token: string) => Promise<T>): Promise<T> {
    try {
      return await run(await getToken())
    } catch (error) {
      if (error instanceof ApiError && isAuthError(error) && onAuthFailure) {
        onAuthFailure(error)
      }
      throw error
    }
  }

  return {
    session: () => call((token) => api.session(token)),
    fleet: () => call((token) => api.fleet(token)),
    deliveries: (filters = {}) => call((token) => api.deliveries(token, filters)),
    deliveryDetail: (id) => call((token) => api.deliveryDetail(token, id)),
    reportSummary: (from, to) => call((token) => api.reportSummary(token, from, to)),
    reportPeriods: (from, to, bucket) =>
      call((token) => api.reportPeriods(token, from, to, bucket)),
    driverPerformance: (from, to) =>
      call((token) => api.driverPerformance(token, from, to)),
  }
}
