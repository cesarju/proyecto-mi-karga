import type { ApiClient, DashboardRequest } from './client'
import { ApiError, toApiError } from './errors'
import {
  parseDeliveries,
  parseDeliveryDetail,
  parseDriverPerformance,
  parseFleet,
  parseReportPeriods,
  parseReportSummary,
  parseSession,
} from './parsers'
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

export interface DashboardApi {
  session(token: string): Promise<SessionInfo>
  fleet(token: string): Promise<FleetResponse>
  deliveries(token: string, filters: DeliveryFilters): Promise<Delivery[]>
  deliveryDetail(token: string, id: string): Promise<DeliveryDetail | null>
  reportSummary(token: string, from: string, to: string): Promise<ReportSummary>
  reportPeriods(
    token: string,
    from: string,
    to: string,
    bucket: ReportBucket,
  ): Promise<ReportPeriod[]>
  driverPerformance(token: string, from: string, to: string): Promise<DriverPerformance[]>
}

export function createDashboardApi(client: ApiClient): DashboardApi {
  async function request<T>(
    payload: DashboardRequest,
    token: string,
    parse: (raw: unknown) => T,
  ): Promise<T> {
    const raw = await client.call(payload, token)
    try {
      return parse(raw)
    } catch (error) {
      throw new ApiError('INVALID_RESPONSE', toApiError(error).message)
    }
  }

  function deliveryRequest(filters: DeliveryFilters): DashboardRequest {
    const payload: { action: 'deliveries' } & DeliveryFilters = {
      action: 'deliveries',
    }
    if (filters.from) payload.from = filters.from
    if (filters.to) payload.to = filters.to
    if (filters.status) payload.status = filters.status
    if (filters.storeId) payload.storeId = filters.storeId
    if (filters.driverId) payload.driverId = filters.driverId
    return payload
  }

  return {
    session: (token) => request({ action: 'session' }, token, parseSession),
    fleet: (token) => request({ action: 'fleet' }, token, parseFleet),
    deliveries: (token, filters) =>
      request(deliveryRequest(filters), token, parseDeliveries),
    deliveryDetail: (token, id) =>
      request({ action: 'deliveryDetail', id }, token, parseDeliveryDetail),
    reportSummary: (token, from, to) =>
      request({ action: 'reportSummary', from, to }, token, parseReportSummary),
    reportPeriods: (token, from, to, bucket) =>
      request({ action: 'reportPeriods', from, to, bucket }, token, parseReportPeriods),
    driverPerformance: (token, from, to) =>
      request({ action: 'driverPerformance', from, to }, token, parseDriverPerformance),
  }
}
