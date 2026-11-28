import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { AuthContextValue } from '../../auth/context'
import { makeAuthContext, makeDriver } from '../../test/fixtures'
import { FleetPage } from './FleetPage'

const authState = vi.hoisted(() => ({ value: null as AuthContextValue | null }))

vi.mock('../../auth/useAuth', () => ({ useAuth: () => authState.value }))
vi.mock('./FleetMap', () => ({ FleetMap: () => <div data-testid="mapa" /> }))

describe('página Flota', () => {
  beforeEach(() => {
    authState.value = makeAuthContext()
  })

  it('muestra totales, conductores y posiciones desactualizadas', async () => {
    const api = makeApiWithFleet()
    render(<FleetPage api={api} />)

    expect(await screen.findByText('Señal antigua')).toBeInTheDocument()
    expect(screen.getByText('En vivo')).toBeInTheDocument()
    expect(screen.getByTestId('mapa')).toBeInTheDocument()
    expect(screen.getAllByText('2')[0]).toBeInTheDocument()
    expect(screen.getByText(/Tienda Central/)).toBeInTheDocument()
  })

  it('muestra estado vacio sin conductores', async () => {
    render(
      <FleetPage
        api={{
          ...makeAuthContext().api,
          fleet: async () => ({
            drivers: [],
            totals: { active: 0, available: 0, outOfService: 0 },
          }),
        }}
      />,
    )
    expect(await screen.findByText('No hay conductores activos')).toBeInTheDocument()
  })

  it('muestra error cuando falla la consulta', async () => {
    render(
      <FleetPage
        api={{
          ...makeAuthContext().api,
          fleet: async () => {
            throw new Error('servidor caído')
          },
        }}
      />,
    )
    expect(await screen.findByRole('alert')).toHaveTextContent('servidor caído')
  })
})

function makeApiWithFleet() {
  const now = Date.now()
  return {
    ...makeAuthContext().api,
    fleet: async () => ({
      drivers: [
        makeDriver({
          driverId: 'fresh',
          recordedAt: new Date(now - 30_000).toISOString(),
        }),
        makeDriver({
          driverId: 'stale',
          driverName: 'Ana',
          nextStoreName: 'Tienda Norte',
          recordedAt: new Date(now - 5 * 60_000).toISOString(),
        }),
      ],
      totals: { active: 2, available: 1, outOfService: 0 },
    }),
  }
}
