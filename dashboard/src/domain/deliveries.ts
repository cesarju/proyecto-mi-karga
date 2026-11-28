import type { Delivery, DeliveryStatus } from '../api/types'

export const STATUS_LABELS: Record<DeliveryStatus, string> = {
  pending: 'Pendiente',
  completed: 'Completada',
  partial: 'Parcial',
  failed: 'Fallida',
}

export interface DeliveryViewFilters {
  from: string
  to: string
  status: string
  storeName: string
  driverName: string
}

export const EMPTY_DELIVERY_FILTERS: DeliveryViewFilters = {
  from: '',
  to: '',
  status: '',
  storeName: '',
  driverName: '',
}

export function filterDeliveries(
  deliveries: readonly Delivery[],
  filters: DeliveryViewFilters,
): Delivery[] {
  const store = filters.storeName.trim().toLocaleLowerCase('es')
  const driver = filters.driverName.trim().toLocaleLowerCase('es')

  return deliveries.filter((delivery) => {
    const day = delivery.createdAt?.slice(0, 10) ?? ''
    if (filters.from && (!day || day < filters.from)) return false
    if (filters.to && (!day || day > filters.to)) return false
    if (
      filters.status &&
      filters.status !== 'all' &&
      filters.status !== delivery.status
    ) {
      return false
    }
    if (store && delivery.storeName.toLocaleLowerCase('es') !== store) return false
    if (driver && delivery.driverName.toLocaleLowerCase('es') !== driver) {
      return false
    }
    return true
  })
}

export function uniqueSorted(values: readonly string[]): string[] {
  return [...new Set(values.filter((value) => value.trim() !== ''))].sort((a, b) =>
    a.localeCompare(b, 'es'),
  )
}

export function statusLabel(status: DeliveryStatus): string {
  return STATUS_LABELS[status]
}
