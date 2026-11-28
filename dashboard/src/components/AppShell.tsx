import { useState } from 'react'

import { useAuth } from '../auth/useAuth'
import { DeliveriesPage } from '../features/deliveries/DeliveriesPage'
import { FleetPage } from '../features/fleet/FleetPage'
import { ReportsPage } from '../features/reports/ReportsPage'

export type DashboardPage = 'flota' | 'entregas' | 'reportes'

const NAV_ITEMS: ReadonlyArray<{ key: DashboardPage; label: string }> = [
  { key: 'flota', label: 'Flota' },
  { key: 'entregas', label: 'Entregas' },
  { key: 'reportes', label: 'Reportes' },
]

export function AppShell(): JSX.Element {
  const [page, setPage] = useState<DashboardPage>('flota')
  const { profile, role, signOut } = useAuth()

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">MiKarga</div>
        <div className="topbar__user">
          <span>
            {profile?.name ?? 'Operador'} ·{' '}
            <span className="role-chip">{role ?? '—'}</span>
          </span>
          <button
            className="button button--ghost"
            type="button"
            onClick={() => void signOut()}
          >
            Cerrar sesión
          </button>
        </div>
      </header>
      <nav className="nav" aria-label="Navegación principal">
        {NAV_ITEMS.map((item) => (
          <button
            key={item.key}
            className={page === item.key ? 'nav__item nav__item--active' : 'nav__item'}
            type="button"
            aria-current={page === item.key ? 'page' : undefined}
            onClick={() => setPage(item.key)}
          >
            {item.label}
          </button>
        ))}
      </nav>
      <main className="content">
        {page === 'flota' ? <FleetPage /> : null}
        {page === 'entregas' ? <DeliveriesPage /> : null}
        {page === 'reportes' ? <ReportsPage /> : null}
      </main>
    </div>
  )
}
