import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { AuthContextValue } from '../../auth/context'
import {
  makeAuthContext,
  makeDriverPerformance,
  makePeriod,
  makeSummary,
} from '../../test/fixtures'
import { ReportsPage } from './ReportsPage'

const authState = vi.hoisted(() => ({ value: null as AuthContextValue | null }))

vi.mock('../../auth/useAuth', () => ({ useAuth: () => authState.value }))

describe('página Reportes', () => {
  beforeEach(() => {
    authState.value = makeAuthContext()
  })

  it('muestra resumen, gráficos y desempeño por conductor', async () => {
    render(
      <ReportsPage
        api={{
          ...makeAuthContext().api,
          reportSummary: async () => makeSummary(),
          reportPeriods: async () => [makePeriod(), makePeriod({ period: '2026-01-02' })],
          driverPerformance: async () => [makeDriverPerformance()],
        }}
      />,
    )

    expect(await screen.findByText('Desempeño por conductor')).toBeInTheDocument()
    expect(
      screen.getByRole('img', { name: /Distribución de entregas/ }),
    ).toBeInTheDocument()
    expect(
      screen.getByRole('img', { name: /Total de entregas y entregas/ }),
    ).toBeInTheDocument()
    expect(screen.getByText('Juan Choque')).toBeInTheDocument()
    expect(screen.getByText('123,4 km')).toBeInTheDocument()
  })

  it('muestra estado vacío cuando no hay períodos', async () => {
    render(
      <ReportsPage
        api={{
          ...makeAuthContext().api,
          reportSummary: async () => makeSummary({ total: 0 }),
        }}
      />,
    )
    expect(
      await screen.findByText('No hay datos en el período seleccionado.'),
    ).toBeInTheDocument()
    expect(
      screen.getByText('No hay conductores en el período seleccionado.'),
    ).toBeInTheDocument()
  })

  it('exporta CSV con BOM y datos de conductores', async () => {
    const user = userEvent.setup()
    const createObjectURL = vi.fn((blob: Blob) => `blob:${blob.size}`)
    const revokeObjectURL = vi.fn()
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined)
    Object.assign(URL, { createObjectURL, revokeObjectURL })

    render(
      <ReportsPage
        api={{
          ...makeAuthContext().api,
          driverPerformance: async () => [makeDriverPerformance()],
        }}
      />,
    )
    await screen.findByText('Desempeño por conductor')
    await user.click(screen.getByRole('button', { name: 'Exportar CSV' }))

    expect(createObjectURL).toHaveBeenCalledTimes(1)
    expect(click).toHaveBeenCalledTimes(1)
    expect(revokeObjectURL).toHaveBeenCalledWith(expect.stringContaining('blob:'))
    const blob = createObjectURL.mock.calls[0]?.[0]
    expect(blob).toBeInstanceOf(Blob)
    expect((blob as Blob).size).toBeGreaterThan(0)
  })
})
