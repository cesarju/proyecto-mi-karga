import { useEffect, useMemo, useState } from 'react'

import type { BoundDashboardApi } from '../../api/boundApi'
import type { FleetResponse } from '../../api/types'
import { useAuth } from '../../auth/useAuth'
import { EmptyState, ErrorState, LoadingState } from '../../components/States'
import { formatPositionAge, toFleetViews, type FleetDriverView } from '../../domain/fleet'
import { toApiError } from '../../api/errors'
import { FleetMap } from './FleetMap'

interface FleetPageProps {
  api?: BoundDashboardApi
}

export function FleetPage({ api }: FleetPageProps): JSX.Element {
  const auth = useAuth()
  const client = api ?? auth.api
  const [fleet, setFleet] = useState<FleetResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [reloadCount, setReloadCount] = useState(0)

  useEffect(() => {
    let active = true
    setLoading(true)
    setError(null)
    client
      .fleet()
      .then((response) => {
        if (active) setFleet(response)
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
  }, [client, reloadCount])

  const views = useMemo<FleetDriverView[]>(
    () => toFleetViews(fleet?.drivers ?? []),
    [fleet],
  )

  return (
    <section aria-labelledby="fleet-title">
      <div className="page-heading">
        <div>
          <h1 id="fleet-title">Flota en ruta</h1>
          <p className="muted">Seguimiento de conductores y vehículos activos.</p>
        </div>
        <button
          className="button button--secondary"
          type="button"
          onClick={() => setReloadCount((count) => count + 1)}
        >
          Actualizar
        </button>
      </div>

      {loading ? <LoadingState label="Cargando flota…" /> : null}
      {!loading && error ? (
        <ErrorState
          label="No se pudo cargar la flota"
          detail={error}
          onRetry={() => setReloadCount((count) => count + 1)}
        />
      ) : null}

      {!loading && !error ? (
        <>
          <div className="cards">
            <article className="card card--metric">
              <span className="card__label">En ruta</span>
              <strong>{fleet?.totals.active ?? 0}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Disponibles</span>
              <strong>{fleet?.totals.available ?? 0}</strong>
            </article>
            <article className="card card--metric">
              <span className="card__label">Fuera de servicio</span>
              <strong>{fleet?.totals.outOfService ?? 0}</strong>
            </article>
          </div>

          {views.length === 0 ? (
            <EmptyState
              label="No hay conductores activos"
              detail="No se registran posiciones para el filtro actual."
            />
          ) : (
            <div className="fleet-layout">
              <FleetMap drivers={views} />
              <aside className="card fleet-list" aria-label="Conductores activos">
                {views.map((driver) => (
                  <article className="fleet-list__item" key={driver.driverId}>
                    <div className="fleet-list__head">
                      <strong>{driver.driverName}</strong>
                      {driver.stale ? (
                        <span className="chip chip--warning">Señal antigua</span>
                      ) : (
                        <span className="chip chip--ok">En vivo</span>
                      )}
                    </div>
                    <p className="muted">
                      {driver.plate} · v{driver.version} · {formatPositionAge(driver)}
                    </p>
                    <p>
                      Próxima parada: <strong>{driver.nextStoreName}</strong>
                    </p>
                    <p className="muted">ETA: {driver.eta ?? 'sin ETA'}</p>
                  </article>
                ))}
              </aside>
            </div>
          )}
        </>
      ) : null}
    </section>
  )
}
