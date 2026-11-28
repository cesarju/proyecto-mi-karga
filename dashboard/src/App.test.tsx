import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { AuthContextValue } from './auth/context'
import { makeAuthContext } from './test/fixtures'
import { App } from './App'

const authState = vi.hoisted(() => ({ value: null as AuthContextValue | null }))

vi.mock('./auth/useAuth', () => ({ useAuth: () => authState.value }))
vi.mock('./features/fleet/FleetMap', () => ({ FleetMap: () => null }))

describe('App y navegación', () => {
  beforeEach(() => {
    authState.value = makeAuthContext()
  })

  it('muestra login cuando no hay sesión', () => {
    authState.value = makeAuthContext({ status: 'signedOut' })
    render(<App />)
    expect(screen.getByRole('heading', { name: 'Panel operativo' })).toBeInTheDocument()
  })

  it('muestra pantalla de sin acceso para roles no autorizados', () => {
    authState.value = makeAuthContext({
      status: 'denied',
      denial: 'El rol «driver» no tiene acceso al panel web.',
    })
    render(<App />)
    expect(screen.getByText('Sin acceso')).toBeInTheDocument()
    expect(screen.getByText(/rol «driver»/)).toBeInTheDocument()
  })

  it('muestra carga mientras verifica la sesión', () => {
    authState.value = makeAuthContext({ status: 'verifying' })
    render(<App />)
    expect(screen.getByRole('status')).toHaveTextContent('Verificando sesión')
  })

  it('navega entre Flota, Entregas y Reportes', async () => {
    const user = userEvent.setup()
    render(<App />)

    expect(
      await screen.findByRole('heading', { name: 'Flota en ruta' }),
    ).toBeInTheDocument()
    const flota = screen.getByRole('button', { name: 'Flota' })
    expect(flota).toHaveAttribute('aria-current', 'page')

    await user.click(screen.getByRole('button', { name: 'Entregas' }))
    expect(screen.getByRole('heading', { name: 'Entregas' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Reportes' }))
    expect(screen.getByRole('heading', { name: 'Reportes' })).toBeInTheDocument()
  })
})
