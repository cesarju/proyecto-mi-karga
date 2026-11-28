import type { DeliveryStatus, ReportPeriod, ReportSummary } from '../api/types'

export interface StatusSlice {
  key: DeliveryStatus
  label: string
  value: number
}

const STATUS_DEFINITIONS: ReadonlyArray<{ key: DeliveryStatus; label: string }> = [
  { key: 'completed', label: 'Completadas' },
  { key: 'pending', label: 'Pendientes' },
  { key: 'partial', label: 'Parciales' },
  { key: 'failed', label: 'Fallidas' },
]

export function statusSlices(
  summary: Pick<ReportSummary, DeliveryStatus>,
): StatusSlice[] {
  return STATUS_DEFINITIONS.map(({ key, label }) => ({
    key,
    label,
    value: summary[key],
  }))
}

export interface PeriodTotals {
  total: number
  completed: number
  pending: number
  partial: number
  failed: number
  distanceKm: number
  durationMinutes: number
}

export function aggregatePeriods(periods: readonly ReportPeriod[]): PeriodTotals {
  return periods.reduce<PeriodTotals>(
    (acc, period) => ({
      total: acc.total + period.total,
      completed: acc.completed + period.completed,
      pending: acc.pending + period.pending,
      partial: acc.partial + period.partial,
      failed: acc.failed + period.failed,
      distanceKm: acc.distanceKm + period.distanceKm,
      durationMinutes: acc.durationMinutes + period.durationMinutes,
    }),
    {
      total: 0,
      completed: 0,
      pending: 0,
      partial: 0,
      failed: 0,
      distanceKm: 0,
      durationMinutes: 0,
    },
  )
}

export function completionRate(completed: number, total: number): number {
  if (total <= 0) return 0
  return Math.round((completed / total) * 1000) / 10
}

export function formatDuration(minutes: number): string {
  const hours = Math.floor(minutes / 60)
  const rest = Math.round(minutes % 60)
  if (hours === 0) return `${rest} min`
  return `${hours} h ${rest} min`
}

export function toDateInputValue(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function lastNDays(
  days: number,
  today: Date = new Date(),
): {
  from: string
  to: string
} {
  const from = new Date(today)
  from.setDate(from.getDate() - Math.max(0, days - 1))
  return { from: toDateInputValue(from), to: toDateInputValue(today) }
}
