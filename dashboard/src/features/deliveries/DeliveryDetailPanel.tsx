import type { DeliveryDetail } from '../../api/types'
import { evidenceLinks } from '../../domain/evidence'
import { EmptyState } from '../../components/States'
import { statusLabel } from '../../domain/deliveries'

interface DeliveryDetailPanelProps {
  detail: DeliveryDetail | null
  loading: boolean
  error: string | null
  onClose: () => void
}

export function DeliveryDetailPanel({
  detail,
  loading,
  error,
  onClose,
}: DeliveryDetailPanelProps): JSX.Element {
  const links = detail ? evidenceLinks(detail) : []
  const highSeverity = (severity: string): boolean =>
    severity.toLocaleLowerCase('es').includes('alto') ||
    severity.toLocaleLowerCase('es') === 'high'

  return (
    <aside className="detail-panel" aria-label="Detalle de entrega" aria-busy={loading}>
      <div className="detail-panel__head">
        <h2>Detalle de entrega</h2>
        <button className="button button--ghost" type="button" onClick={onClose}>
          Cerrar
        </button>
      </div>
      {loading ? <p className="muted">Cargando detalle…</p> : null}
      {!loading && error ? (
        <p className="form-error" role="alert">
          {error}
        </p>
      ) : null}
      {!loading && !error && !detail ? (
        <EmptyState label="No se encontró la entrega." />
      ) : null}
      {!loading && detail ? (
        <>
          <dl className="detail-grid">
            <dt>ID</dt>
            <dd>{detail.id}</dd>
            <dt>Estado</dt>
            <dd>{statusLabel(detail.status)}</dd>
            <dt>Tienda</dt>
            <dd>{detail.storeName}</dd>
            <dt>Conductor</dt>
            <dd>{detail.driverName}</dd>
            <dt>Carga / Ruta</dt>
            <dd>
              {detail.loadId} / {detail.routeId}
            </dd>
            <dt>Recibido por</dt>
            <dd>{detail.receivedBy ?? 'Sin registro'}</dd>
          </dl>

          <h3>Productos</h3>
          {detail.items.length === 0 ? (
            <p className="muted">Sin productos registrados.</p>
          ) : (
            <table className="table table--compact">
              <thead>
                <tr>
                  <th>Producto</th>
                  <th>Entregado</th>
                  <th>Pendiente</th>
                </tr>
              </thead>
              <tbody>
                {detail.items.map((item, index) => (
                  <tr key={`${item.productName}-${index}`}>
                    <td>{item.productName}</td>
                    <td>{item.qtyDelivered}</td>
                    <td>{item.qtyPending}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <h3>Incidencias</h3>
          {detail.incidents.length === 0 ? (
            <p className="muted">Sin incidencias registradas.</p>
          ) : (
            <ul className="incident-list">
              {detail.incidents.map((incident, index) => (
                <li key={`${incident.type}-${index}`}>
                  <span
                    className={
                      highSeverity(incident.severity)
                        ? 'chip chip--danger'
                        : 'chip chip--neutral'
                    }
                  >
                    {incident.severity}
                  </span>
                  <strong>{incident.type}</strong>
                  <p>{incident.description}</p>
                  <small>{incident.createdAt}</small>
                </li>
              ))}
            </ul>
          )}

          <h3>Evidencia</h3>
          {links.length === 0 ? (
            <p className="muted">Sin evidencia ni firma registrada.</p>
          ) : (
            <ul className="link-list">
              {links.map((link) => (
                <li key={link.label}>
                  <a href={link.url} target="_blank" rel="noreferrer">
                    {link.label}
                  </a>
                </li>
              ))}
            </ul>
          )}
        </>
      ) : null}
    </aside>
  )
}
