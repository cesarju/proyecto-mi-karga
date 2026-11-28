import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { AuthContextValue } from '../../auth/context'
import { makeAuthContext, makeDelivery, makeDetail } from '../../test/fixtures'
import { DeliveriesPage } from './DeliveriesPage'

const authState = vi.hoisted(() => ({ value: null as AuthContextValue | null }))

vi.mock('../../auth/useAuth', () => ({ useAuth: () => authState.value }))

const rows = [
  makeDelivery({
    id: 'del-1',
    storeName: 'Tienda Central',
    driverName: 'Juan Choque',
    status: 'completed',
    createdAt: '2026-01-05T10:00:00Z',
  }),
  makeDelivery({
    id: 'del-2',
    storeName: 'Tienda Norte',
    driverName: 'Ana Pérez',
    status: 'pending',
    createdAt: '2026-01-10T10:00:00Z',
  }),
]

describe('página Entregas', () => {
  beforeEach(() => {
    authState.value = makeAuthContext()
  })

  it('filtra por tienda y muestra estado vacío', async () => {
    render(
      <DeliveriesPage
        api={{
          ...makeAuthContext().api,
          deliveries: async () => rows,
        }}
      />,
    )

    expect(await screen.findByText('del-1')).toBeInTheDocument()
    expect(screen.getByText('del-2')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Tienda'), {
      target: { value: 'Tienda Norte' },
    })
    await waitFor(() => expect(screen.queryByText('del-1')).not.toBeInTheDocument())
    expect(screen.getByText('del-2')).toBeInTheDocument()

    fireEvent.change(screen.getByLabelText('Desde'), {
      target: { value: '2099-01-01' },
    })
    expect(
      await screen.findByText('No hay entregas para los filtros seleccionados.'),
    ).toBeInTheDocument()
  })

  it('abre el detalle con enlaces de evidencia e incidencias', async () => {
    const user = userEvent.setup()
    render(
      <DeliveriesPage
        api={{
          ...makeAuthContext().api,
          deliveries: async () => rows,
          deliveryDetail: async () => makeDetail(),
        }}
      />,
    )

    await user.click(await screen.findByLabelText('Ver entrega del-1'))

    expect(await screen.findByRole('link', { name: 'Ver evidencia' })).toHaveAttribute(
      'href',
      'https://example.com/evidencia.jpg',
    )
    expect(screen.getByRole('link', { name: 'Ver firma' })).toBeInTheDocument()
    expect(screen.getByText('Faltaron dos unidades')).toBeInTheDocument()
    expect(screen.getByText('Leche 1 L')).toBeInTheDocument()
  })

  it('indica cuando no hay evidencia ni firma', async () => {
    const user = userEvent.setup()
    render(
      <DeliveriesPage
        api={{
          ...makeAuthContext().api,
          deliveries: async () => rows,
          deliveryDetail: async () =>
            makeDetail({ evidenceUrl: null, signatureUrl: null }),
        }}
      />,
    )

    await user.click(await screen.findByLabelText('Ver entrega del-2'))
    expect(
      await screen.findByText('Sin evidencia ni firma registrada.'),
    ).toBeInTheDocument()
  })

  it('muestra error al cargar entregas', async () => {
    render(
      <DeliveriesPage
        api={{
          ...makeAuthContext().api,
          deliveries: async () => {
            throw new Error('RLS bloqueó la consulta')
          },
        }}
      />,
    )
    expect(await screen.findByRole('alert')).toHaveTextContent('RLS bloqueó la consulta')
  })
})
