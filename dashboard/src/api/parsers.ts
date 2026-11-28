import type {
  Delivery,
  DeliveryDetail,
  DeliveryIncident,
  DeliveryItem,
  DeliveryStatus,
  DriverPerformance,
  FleetDriver,
  FleetResponse,
  ReportPeriod,
  ReportSummary,
  SessionInfo,
} from './types'
import {
  asObject,
  mapArray,
  optionalNumber,
  optionalString,
  requiredBoolean,
  requiredNumber,
  requiredString,
} from './parse'

const STATUSES: readonly DeliveryStatus[] = ['pending', 'completed', 'partial', 'failed']

function parseStatus(value: unknown, field: string): DeliveryStatus {
  const text = requiredString(value, field)
  const status = STATUSES.find((candidate) => candidate === text)
  if (!status) {
    throw new Error(`Estado desconocido en ${field}: ${text}`)
  }
  return status
}

export function parseSession(raw: unknown): SessionInfo {
  const value = asObject(raw, 'session')
  return {
    uid: requiredString(value.uid, 'session.uid'),
    role: requiredString(value.role, 'session.role'),
    name: requiredString(value.name, 'session.name'),
    active: requiredBoolean(value.active, 'session.active'),
  }
}

export function parseFleet(raw: unknown): FleetResponse {
  const value = asObject(raw, 'fleet')
  const totals = asObject(value.totals, 'fleet.totals')
  return {
    drivers: mapArray(value.drivers, 'fleet.drivers', parseDriver),
    totals: {
      active: requiredNumber(totals.active, 'fleet.totals.active'),
      available: requiredNumber(totals.available, 'fleet.totals.available'),
      outOfService: requiredNumber(totals.outOfService, 'fleet.totals.outOfService'),
    },
  }
}

function parseDriver(value: Record<string, unknown>, index: number): FleetDriver {
  const field = `fleet.drivers[${index}]`
  return {
    driverId: requiredString(value.driverId, `${field}.driverId`),
    driverName: requiredString(value.driverName, `${field}.driverName`),
    vehicleId: requiredString(value.vehicleId, `${field}.vehicleId`),
    plate: requiredString(value.plate, `${field}.plate`),
    loadId: requiredString(value.loadId, `${field}.loadId`),
    routeId: requiredString(value.routeId, `${field}.routeId`),
    version: requiredNumber(value.version, `${field}.version`),
    lat: requiredNumber(value.lat, `${field}.lat`),
    lng: requiredNumber(value.lng, `${field}.lng`),
    speed: optionalNumber(value.speed, `${field}.speed`),
    recordedAt: requiredString(value.recordedAt, `${field}.recordedAt`),
    nextStopId: requiredString(value.nextStopId, `${field}.nextStopId`),
    nextStoreName: requiredString(value.nextStoreName, `${field}.nextStoreName`),
    eta: optionalString(value.eta, `${field}.eta`),
  }
}

export function parseDeliveries(raw: unknown): Delivery[] {
  const value = asObject(raw, 'deliveries')
  return mapArray(value.deliveries, 'deliveries.deliveries', (item, index) =>
    parseDelivery(item, index),
  )
}

function parseDelivery(value: Record<string, unknown>, index: number): Delivery {
  const field = `deliveries[${index}]`
  return {
    id: requiredString(value.id, `${field}.id`),
    status: parseStatus(value.status, `${field}.status`),
    storeName: requiredString(value.storeName, `${field}.storeName`),
    driverName: requiredString(value.driverName, `${field}.driverName`),
    loadId: requiredString(value.loadId, `${field}.loadId`),
    routeId: requiredString(value.routeId, `${field}.routeId`),
    seq: optionalNumber(value.seq, `${field}.seq`),
    eta: optionalString(value.eta, `${field}.eta`),
    createdAt: optionalString(value.createdAt, `${field}.createdAt`),
    evidenceUrl: optionalString(value.evidenceUrl, `${field}.evidenceUrl`),
    signatureUrl: optionalString(value.signatureUrl, `${field}.signatureUrl`),
    receivedBy: optionalString(value.receivedBy, `${field}.receivedBy`),
  }
}

export function parseDeliveryDetail(raw: unknown): DeliveryDetail | null {
  const value = asObject(raw, 'deliveryDetail')
  if (value.delivery === null || value.delivery === undefined) return null
  const detail = asObject(value.delivery, 'deliveryDetail.delivery')
  return {
    id: requiredString(detail.id, 'delivery.id'),
    status: parseStatus(detail.status, 'delivery.status'),
    storeName: requiredString(detail.storeName, 'delivery.storeName'),
    driverName: requiredString(detail.driverName, 'delivery.driverName'),
    loadId: requiredString(detail.loadId, 'delivery.loadId'),
    routeId: requiredString(detail.routeId, 'delivery.routeId'),
    createdAt: optionalString(detail.createdAt, 'delivery.createdAt'),
    receivedBy: optionalString(detail.receivedBy, 'delivery.receivedBy'),
    evidenceUrl: optionalString(detail.evidenceUrl, 'delivery.evidenceUrl'),
    signatureUrl: optionalString(detail.signatureUrl, 'delivery.signatureUrl'),
    items: mapArray(detail.items, 'delivery.items', parseItem),
    incidents: mapArray(detail.incidents, 'delivery.incidents', parseIncident),
  }
}

function parseItem(value: Record<string, unknown>, index: number): DeliveryItem {
  const field = `delivery.items[${index}]`
  return {
    productName: requiredString(value.productName, `${field}.productName`),
    qtyDelivered: requiredNumber(value.qtyDelivered, `${field}.qtyDelivered`),
    qtyPending: requiredNumber(value.qtyPending, `${field}.qtyPending`),
  }
}

function parseIncident(value: Record<string, unknown>, index: number): DeliveryIncident {
  const field = `delivery.incidents[${index}]`
  return {
    type: requiredString(value.type, `${field}.type`),
    severity: requiredString(value.severity, `${field}.severity`),
    description: requiredString(value.description, `${field}.description`),
    createdAt: requiredString(value.createdAt, `${field}.createdAt`),
  }
}

export function parseReportSummary(raw: unknown): ReportSummary {
  const value = asObject(asObject(raw, 'reportSummary').summary, 'summary')
  return {
    total: requiredNumber(value.total, 'summary.total'),
    completed: requiredNumber(value.completed, 'summary.completed'),
    pending: requiredNumber(value.pending, 'summary.pending'),
    partial: requiredNumber(value.partial, 'summary.partial'),
    failed: requiredNumber(value.failed, 'summary.failed'),
    distanceKm: requiredNumber(value.distanceKm, 'summary.distanceKm'),
    durationMinutes: requiredNumber(value.durationMinutes, 'summary.durationMinutes'),
    onTime: requiredNumber(value.onTime, 'summary.onTime'),
    late: requiredNumber(value.late, 'summary.late'),
  }
}

export function parseReportPeriods(raw: unknown): ReportPeriod[] {
  const value = asObject(raw, 'reportPeriods')
  return mapArray(value.periods, 'reportPeriods.periods', (item, index) => {
    const field = `reportPeriods.periods[${index}]`
    return {
      period: requiredString(item.period, `${field}.period`),
      total: requiredNumber(item.total, `${field}.total`),
      completed: requiredNumber(item.completed, `${field}.completed`),
      pending: requiredNumber(item.pending, `${field}.pending`),
      partial: requiredNumber(item.partial, `${field}.partial`),
      failed: requiredNumber(item.failed, `${field}.failed`),
      distanceKm: requiredNumber(item.distanceKm, `${field}.distanceKm`),
      durationMinutes: requiredNumber(item.durationMinutes, `${field}.durationMinutes`),
    }
  })
}

export function parseDriverPerformance(raw: unknown): DriverPerformance[] {
  const value = asObject(raw, 'driverPerformance')
  return mapArray(value.drivers, 'driverPerformance.drivers', (item, index) => {
    const field = `driverPerformance.drivers[${index}]`
    return {
      driverId: requiredString(item.driverId, `${field}.driverId`),
      driverName: requiredString(item.driverName, `${field}.driverName`),
      total: requiredNumber(item.total, `${field}.total`),
      completed: requiredNumber(item.completed, `${field}.completed`),
      partial: requiredNumber(item.partial, `${field}.partial`),
      failed: requiredNumber(item.failed, `${field}.failed`),
      distanceKm: requiredNumber(item.distanceKm, `${field}.distanceKm`),
      durationMinutes: requiredNumber(item.durationMinutes, `${field}.durationMinutes`),
      highIncidents: requiredNumber(item.highIncidents, `${field}.highIncidents`),
      completionRate: requiredNumber(item.completionRate, `${field}.completionRate`),
    }
  })
}
