import { useEffect, useState } from 'react'

import type { BoundDashboardApi } from '../../api/boundApi'
import { toApiError } from '../../api/errors'
import type {
  DriverPerformance,
  ReportBucket,
  ReportPeriod,
  ReportSummary,
} from '../../api/types'
import { useAuth } from '../../auth/useAuth'
import { EmptyState, ErrorState, LoadingState } from '../../components/States'
import { csvWithBom, type CsvValue } from '../../domain/csv'
import {
  completionRate,
  formatDuration,
  lastNDays,
  statusSlices,
} from '../../domain/reports'
import { PeriodsChart } from './PeriodsChart'
import { StatusChart } from './StatusChart'

interface ReportsPageProps {
  api?: BoundDashboardApi
}

const BUCKETS: ReadonlyArray<{ value: ReportBucket; label: string }> = [
  { value: 'day', label: 'Día' },
  { value: 'week', label: 'Semana' },
  { value: 'month', label: 'Mes' },
]

function format(value: number, digits = 0): string {
  return new Intl.NumberFormat('es-BO', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  }).format(value)
}

export function ReportsPage({ api }: ReportsPageProps): JSX.Element {
  const auth = useAuth()
  const client = api ?? auth.api
  const [range, setRange] = useState(() => lastNDays(30))
  const [bucket, setBucket] = useState<ReportBucket>('day')
  const [summary, setSummary] = useState<ReportSummary | null>(null)
  const [periods, setPeriods] = useState<ReportPeriod[]>([])
  const [drivers, setDrivers] = useState<DriverPerformance[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [reloadCount, setReloadCount] = useState(0)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    Promise.all([
      client.reportSummary(range.from, range.to),
      client.reportPeriods(range.from, range.to, bucket),
      client.driverPerformance(range.from, range.to),
    ])
      .then(([summaryData, periodsData, driversData]) => {
        if (active) {
          setSummary(summaryData)
          setPeriods(periodsData)
          setDrivers(driversData)
        }
      })
      .catch((failure: unknown) => {
        if (active) setError(toApiError(failure).message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [client, range.from, range.to, bucket, reloadCount])

  function exportCsv(): void {
    const rows: CsvValue[][] = [
      [
        'Conductor',
        'Total',
        'Completadas',
        'Parciales',
        'Fallidas',
        'Distancia (km)',
        'Duración (min)',
        'Incidencias altas',
        '% cumplimiento',
      ],
      ...drivers.map((driver) => [
        driver.driverName,
        driver.total,
        driver.completed,
        driver.partial,
        driver.failed,
        driver.distanceKm,
        driver.durationMinutes,
        driver.highIncidents,
        driver.completionRate,
      ]),
    ]
    const blob = new Blob([csvWithBom(rows)], {
      type: 'text/csv;charset=utf-8;',
    })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `reporte-conductores_${range.from}_${range.to}.csv`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
  }

  return (
    <section aria-labelledby="reports-title">
      <div className="page-heading">
        <div>
          <h1 id="reports-title">Reportes</h1>
          <p className="muted">Resumen operativo y desempeño por conductor.</p>
        </div>
        <button
          className="button button--secondary"
          type="button"
          onClick={() => setReloadCount((count) => count + 1)}
        >
          Actualizar
        </button>
      </div>

      <div className="card filters" aria-label="Filtros de reportes">
        <label>
          Desde
          <input
            type="date"
            value={range.from}
            onChange={(event) =>
              setRange((current) => ({ ...current, from: event.target.value }))
            }
          />
        </label>
        <label>
          Hasta
          <input
            type="date"
            value={range.to}
            onChange={(event) =>
              setRange((current) => ({ ...current, to: event.target.value }))
            }
          />
        </label>
        <label>
          Agrupar por
          <select
            value={bucket}
            onChange={(event) => setBucket(event.target.value as ReportBucket)}
          >
            {BUCKETS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </label>
      </div>

      {loading ? <LoadingState label="Generando reportes…" /> : null}
      {!loading && error ? (
        <ErrorState
          label="No se pudieron generar los reportes"
          detail={error}
          onRetry={() => setReloadCount((count) => count + 1)}
        />
      ) : null}

      {!loading && !error && summary ? (
        <>
          <div className="cards">
            <article className="card card--metric">
              <span className="card__label">Total entregas</span>
              <strong>{format(summary.total)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Completadas</span>
              <strong>{format(summary.completed)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Pendientes</span>
              <strong>{format(summary.pending)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Parciales</span>
              <strong>{format(summary.partial)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Fallidas</span>
              <strong>{format(summary.failed)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Distancia</span>
              <strong>{format(summary.distanceKm, 1)} km</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Duración</span>
              <strong>{formatDuration(summary.durationMinutes)}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">A tiempo / Tarde</span>
              <strong>
                {format(summary.onTime)} / {format(summary.late)}
              </strong>
            </article>
          </div>

          <div className="charts-grid">
            <StatusChart slices={statusSlices(summary)} />
            {periods.length === 0 ? (
              <div className="card chart-card">
                <h2>Entregas por período</h2>
                <EmptyState label="No hay datos en el período seleccionado." />
              </div>
            ) : (
              <PeriodsChart periods={periods} />
            )}
          </div>

          <div className="card table-wrapper">
            <div className="table-heading">
              <h2>Desempeño por conductor</h2>
              <button
                className="button button--primary"
                type="button"
                onClick={exportCsv}
              >
                Exportar CSV
              </button>
            </div>
            {drivers.length === 0 ? (
              <EmptyState label="No hay conductores en el período seleccionado." />
            ) : (
              <table className="table">
                <thead>
                  <tr>
                    <th>Conductor</th>
                    <th>Total</th>
                    <th>Completadas</th>
                    <th>Parciales</th>
                    <th>Fallidas</th>
                    <th>Distancia (km)</th>
                    <th>Duración</th>
                    <th>Incidencias altas</th>
                    <th>Cumplimiento</th>
                  </tr>
                </thead>
                <tbody>
                  {drivers.map((driver) => (
                    <tr key={driver.driverId}>
                      <td>{driver.driverName}</td>
                      <td>{format(driver.total)}</td>
                      <td>{format(driver.completed)}</td>
                      <td>{format(driver.partial)}</td>
                      <td>{format(driver.failed)}</td>
                      <td>{format(driver.distanceKm, 1)}</td>
                      <td>{formatDuration(driver.durationMinutes)}</td>
                      <td>{format(driver.highIncidents)}</td>
                      <td>{format(driver.completionRate, 1)}%</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
          <p className="muted table-note">
            Cumplimiento calculado como entregas completadas sobre total. Ejemplo:{' '}
            {format(completionRate(summary.completed, summary.total), 1)}%.
          </p>
        </>
      ) : null}
    </section>
  )
}
