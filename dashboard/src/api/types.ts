export type DashboardRole = 'admin' | 'logistics'

export interface SessionInfo {
  uid: string
  role: string
  name: string
  active: boolean
}

export interface FleetDriver {
  driverId: string
  driverName: string
  vehicleId: string
  plate: string
  loadId: string
  routeId: string
  version: number
  lat: number
  lng: number
  speed: number | null
  recordedAt: string
  nextStopId: string
  nextStoreName: string
  eta: string | null
}

export interface FleetTotals {
  active: number
  available: number
  outOfService: number
}

export interface FleetResponse {
  drivers: FleetDriver[]
  totals: FleetTotals
}

export type DeliveryStatus = 'pending' | 'completed' | 'partial' | 'failed'

export interface Delivery {
  id: string
  status: DeliveryStatus
  storeName: string
  driverName: string
  loadId: string
  routeId: string
  seq: number | null
  eta: string | null
  createdAt: string | null
  evidenceUrl: string | null
  signatureUrl: string | null
  receivedBy: string | null
}

export interface DeliveryFilters {
  from?: string
  to?: string
  status?: string
  storeId?: string
  driverId?: string
}

export interface DeliveryItem {
  productName: string
  qtyDelivered: number
  qtyPending: number
}

export interface DeliveryIncident {
  type: string
  severity: string
  description: string
  createdAt: string
}

export interface DeliveryDetail {
  id: string
  status: DeliveryStatus
  storeName: string
  driverName: string
  loadId: string
  routeId: string
  createdAt: string | null
  receivedBy: string | null
  evidenceUrl: string | null
  signatureUrl: string | null
  items: DeliveryItem[]
  incidents: DeliveryIncident[]
}

export interface ReportSummary {
  total: number
  completed: number
  pending: number
  partial: number
  failed: number
  distanceKm: number
  durationMinutes: number
  onTime: number
  late: number
}

export type ReportBucket = 'day' | 'week' | 'month'

export interface ReportPeriod {
  period: string
  total: number
  completed: number
  pending: number
  partial: number
  failed: number
  distanceKm: number
  durationMinutes: number
}

export interface DriverPerformance {
  driverId: string
  driverName: string
  total: number
  completed: number
  partial: number
  failed: number
  distanceKm: number
  durationMinutes: number
  highIncidents: number
  completionRate: number
}
