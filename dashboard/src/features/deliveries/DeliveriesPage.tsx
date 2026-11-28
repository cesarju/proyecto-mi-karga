import { useEffect, useMemo, useState, type KeyboardEvent } from 'react'

import type { BoundDashboardApi } from '../../api/boundApi'
import { toApiError } from '../../api/errors'
import type { Delivery, DeliveryDetail } from '../../api/types'
import { useAuth } from '../../auth/useAuth'
import { EmptyState, ErrorState, LoadingState } from '../../components/States'
import {
  EMPTY_DELIVERY_FILTERS,
  filterDeliveries,
  statusLabel,
  STATUS_LABELS,
  uniqueSorted,
  type DeliveryViewFilters,
} from '../../domain/deliveries'
import { DeliveryDetailPanel } from './DeliveryDetailPanel'

interface DeliveriesPageProps {
  api?: BoundDashboardApi
}

const STATUS_OPTIONS: ReadonlyArray<{ value: string; label: string }> = [
  { value: '', label: 'Todos los estados' },
  ...Object.entries(STATUS_LABELS).map(([value, label]) => ({ value, label })),
]

export function DeliveriesPage({ api }: DeliveriesPageProps): JSX.Element {
  const auth = useAuth()
  const client = api ?? auth.api
  const [filters, setFilters] = useState<DeliveryViewFilters>(EMPTY_DELIVERY_FILTERS)
  const [rows, setRows] = useState<Delivery[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [reloadCount, setReloadCount] = useState(0)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [detail, setDetail] = useState<DeliveryDetail | null>(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    client
      .deliveries({
        from: filters.from || undefined,
        to: filters.to || undefined,
        status: filters.status || undefined,
      })
      .then((response) => {
        if (active) setRows(response)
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
  }, [client, filters.from, filters.to, filters.status, reloadCount])

  const visibleRows = useMemo(() => filterDeliveries(rows, filters), [rows, filters])
  const storeOptions = useMemo(
    () => uniqueSorted(rows.map((row) => row.storeName)),
    [rows],
  )
  const driverOptions = useMemo(
    () => uniqueSorted(rows.map((row) => row.driverName)),
    [rows],
  )

  function updateFilter(key: keyof DeliveryViewFilters, value: string): void {
    setFilters((current) => ({ ...current, [key]: value }))
  }

  async function openDetail(id: string): Promise<void> {
    setSelectedId(id)
    setDetail(null)
    setDetailLoading(true)
    setDetailError(null)
    try {
      const response = await client.deliveryDetail(id)
      setDetail(response)
    } catch (failure) {
      setDetailError(toApiError(failure).message)
    } finally {
      setDetailLoading(false)
    }
  }

  function handleRowKey(event: KeyboardEvent<HTMLTableRowElement>, id: string): void {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault()
      void openDetail(id)
    }
  }

  return (
    <section aria-labelledby="deliveries-title">
      <div className="page-heading">
        <div>
          <h1 id="deliveries-title">Entregas</h1>
          <p className="muted">Consulta entregas, evidencias e incidencias.</p>
        </div>
        <button
          className="button button--secondary"
          type="button"
          onClick={() => setReloadCount((count) => count + 1)}
        >
          Actualizar
        </button>
      </div>

      <div className="card filters" aria-label="Filtros de entregas">
        <label>
          Desde
          <input
            type="date"
            value={filters.from}
            onChange={(event) => updateFilter('from', event.target.value)}
          />
        </label>
        <label>
          Hasta
          <input
            type="date"
            value={filters.to}
            onChange={(event) => updateFilter('to', event.target.value)}
          />
        </label>
        <label>
          Estado
          <select
            value={filters.status}
            onChange={(event) => updateFilter('status', event.target.value)}
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </label>
        <label>
          Tienda
          <select
            value={filters.storeName}
            onChange={(event) => updateFilter('storeName', event.target.value)}
          >
            <option value="">Todas las tiendas</option>
            {storeOptions.map((store) => (
              <option key={store} value={store}>
                {store}
              </option>
            ))}
          </select>
        </label>
        <label>
          Conductor
          <select
            value={filters.driverName}
            onChange={(event) => updateFilter('driverName', event.target.value)}
          >
            <option value="">Todos los conductores</option>
            {driverOptions.map((driver) => (
              <option key={driver} value={driver}>
                {driver}
              </option>
            ))}
          </select>
        </label>
      </div>

      {loading ? <LoadingState label="Cargando entregas…" /> : null}
      {!loading && error ? (
        <ErrorState
          label="No se pudieron cargar las entregas"
          detail={error}
          onRetry={() => setReloadCount((count) => count + 1)}
        />
      ) : null}

      {!loading && !error && visibleRows.length === 0 ? (
        <EmptyState
          label="No hay entregas para los filtros seleccionados."
          detail="Prueba con otro rango de fechas o estado."
        />
      ) : null}

      {!loading && !error && visibleRows.length > 0 ? (
        <div
          className={
            selectedId
              ? 'deliveries-layout deliveries-layout--split'
              : 'deliveries-layout'
          }
        >
          <div className="card table-wrapper">
            <table className="table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Tienda</th>
                  <th>Conductor</th>
                  <th>Estado</th>
                  <th>Secuencia</th>
                  <th>ETA</th>
                  <th>Creada</th>
                </tr>
              </thead>
              <tbody>
                {visibleRows.map((row) => (
                  <tr
                    key={row.id}
                    tabIndex={0}
                    aria-label={`Ver entrega ${row.id}`}
                    onClick={() => void openDetail(row.id)}
                    onKeyDown={(event) => handleRowKey(event, row.id)}
                  >
                    <td>{row.id}</td>
                    <td>{row.storeName}</td>
                    <td>{row.driverName}</td>
                    <td>
                      <span className={`chip chip--status-${row.status}`}>
                        {statusLabel(row.status)}
                      </span>
                    </td>
                    <td>{row.seq ?? '—'}</td>
                    <td>{row.eta ?? '—'}</td>
                    <td>{row.createdAt?.slice(0, 16).replace('T', ' ') ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {selectedId ? (
            <DeliveryDetailPanel
              detail={detail}
              loading={detailLoading}
              error={detailError}
              onClose={() => setSelectedId(null)}
            />
          ) : null}
        </div>
      ) : null}
    </section>
  )
}
