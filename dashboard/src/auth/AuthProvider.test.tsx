import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import type { Auth, User } from 'firebase/auth'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { DashboardApi } from '../api/dashboardApi'
import { ApiError } from '../api/errors'
import type { SessionInfo } from '../api/types'
import { makeSession } from '../test/fixtures'
import { AuthProvider } from './AuthProvider'
import { useAuth } from './useAuth'

const mocks = vi.hoisted(() => ({
  onAuthStateChanged: vi.fn(),
  signInWithEmailAndPassword: vi.fn(),
  signOut: vi.fn(),
  getFirebaseAuth: vi.fn(),
  createDefaultDashboardApi: vi.fn(),
  createUnavailableDashboardApi: vi.fn(),
}))

vi.mock('firebase/auth', () => ({
  onAuthStateChanged: mocks.onAuthStateChanged,
  signInWithEmailAndPassword: mocks.signInWithEmailAndPassword,
  signOut: mocks.signOut,
}))

vi.mock('../lib/clients', () => ({
  getFirebaseAuth: mocks.getFirebaseAuth,
  createDefaultDashboardApi: mocks.createDefaultDashboardApi,
  createUnavailableDashboardApi: mocks.createUnavailableDashboardApi,
}))

function apiReturning(session: () => Promise<SessionInfo>): DashboardApi {
  return {
    session: vi.fn(session),
    fleet: vi.fn(async () => ({
      drivers: [],
      totals: { active: 0, available: 0, outOfService: 0 },
    })),
    deliveries: vi.fn(async () => []),
    deliveryDetail: vi.fn(async () => null),
    reportSummary: vi.fn(async () => ({
      total: 0,
      completed: 0,
      pending: 0,
      partial: 0,
      failed: 0,
      distanceKm: 0,
      durationMinutes: 0,
      onTime: 0,
      late: 0,
    })),
    reportPeriods: vi.fn(async () => []),
    driverPerformance: vi.fn(async () => []),
  }
}

function fakeUser(uid = 'uid-1', tokenFails = false): User {
  return {
    uid,
    getIdToken: tokenFails
      ? vi.fn(async () => {
          throw new Error('token expirado')
        })
      : vi.fn(async () => 'id-token'),
  } as unknown as User
}

function emitUser(user: User | null): void {
  const calls = mocks.onAuthStateChanged.mock.calls
  const callback = calls[calls.length - 1]?.[1] as unknown as
    ((value: User | null) => void) | undefined
  expect(callback).toBeTypeOf('function')
  act(() => callback?.(user))
}

function AuthConsumer(): JSX.Element {
  const { status, role, signIn, signOut } = useAuth()
  return (
    <div>
      <span data-testid="status">{status}</span>
      <span data-testid="role">{role ?? ''}</span>
      <button type="button" onClick={() => void signIn(' ana@mikarga.bo ', 'clave')}>
        ingresar
      </button>
      <button type="button" onClick={() => void signOut()}>
        salir
      </button>
    </div>
  )
}

function renderProvider(): void {
  render(
    <AuthProvider>
      <AuthConsumer />
    </AuthProvider>,
  )
}

describe('AuthProvider', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mocks.getFirebaseAuth.mockReturnValue({} as Auth)
    mocks.onAuthStateChanged.mockImplementation(() => () => undefined)
    mocks.createDefaultDashboardApi.mockReturnValue(
      apiReturning(async () => makeSession()),
    )
    mocks.createUnavailableDashboardApi.mockImplementation((reason: string) =>
      apiReturning(async () => {
        throw new ApiError('CONFIG', reason)
      }),
    )
  })

  it('deja entrar a logistics activo y usa el ID token', async () => {
    renderProvider()
    emitUser(fakeUser())

    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('ready'))
    expect(screen.getByTestId('role')).toHaveTextContent('logistics')
    const api = mocks.createDefaultDashboardApi.mock.results[0]?.value as DashboardApi
    expect(api.session).toHaveBeenCalledWith('id-token')
  })

  it('muestra sin acceso para driver', async () => {
    mocks.createDefaultDashboardApi.mockReturnValue(
      apiReturning(async () => makeSession({ role: 'driver' })),
    )
    renderProvider()
    emitUser(fakeUser())

    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('denied'))
  })

  it('muestra sin acceso para usuario inactivo', async () => {
    mocks.createDefaultDashboardApi.mockReturnValue(
      apiReturning(async () => makeSession({ active: false })),
    )
    renderProvider()
    emitUser(fakeUser('uid-inactive'))

    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('denied'))
  })

  it('cierra sesion si el token expira', async () => {
    renderProvider()
    emitUser(fakeUser('uid-expired', true))

    await waitFor(() =>
      expect(screen.getByTestId('status')).toHaveTextContent('signedOut'),
    )
    expect(mocks.signOut).toHaveBeenCalled()
  })

  it('cierra sesion si la API responde 401', async () => {
    mocks.createDefaultDashboardApi.mockReturnValue(
      apiReturning(async () => {
        throw new ApiError('UNAUTHENTICATED', 'Token inválido')
      }),
    )
    renderProvider()
    emitUser(fakeUser('uid-401'))

    await waitFor(() =>
      expect(screen.getByTestId('status')).toHaveTextContent('signedOut'),
    )
    expect(mocks.signOut).toHaveBeenCalled()
  })

  it('inicia y cierra sesion con Firebase', async () => {
    const user = userEvent.setup()
    renderProvider()
    await user.click(screen.getByRole('button', { name: 'ingresar' }))
    expect(mocks.signInWithEmailAndPassword).toHaveBeenCalledWith(
      {},
      'ana@mikarga.bo',
      'clave',
    )

    await user.click(screen.getByRole('button', { name: 'salir' }))
    expect(mocks.signOut).toHaveBeenCalled()
    await waitFor(() =>
      expect(screen.getByTestId('status')).toHaveTextContent('signedOut'),
    )
  })

  it('muestra error de configuracion', async () => {
    mocks.createDefaultDashboardApi.mockImplementation(() => {
      throw new ApiError('CONFIG', 'Faltan variables')
    })
    renderProvider()
    emitUser(fakeUser())
    await waitFor(() => expect(screen.getByTestId('status')).toHaveTextContent('error'))
  })
})
