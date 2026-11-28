import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { LoginPage } from './LoginPage'

const signIn = vi.hoisted(() => vi.fn())

vi.mock('../auth/useAuth', () => ({ useAuth: () => ({ signIn }) }))

describe('pantalla de login', () => {
  beforeEach(() => {
    signIn.mockReset()
  })

  it('renderiza el formulario y envia las credenciales', async () => {
    const user = userEvent.setup()
    render(<LoginPage />)

    await user.type(screen.getByLabelText('Correo electrónico'), 'ana@mikarga.bo')
    await user.type(screen.getByLabelText('Contraseña'), 'secreto123')
    await user.click(screen.getByRole('button', { name: 'Ingresar' }))

    expect(signIn).toHaveBeenCalledWith('ana@mikarga.bo', 'secreto123')
  })

  it('muestra el error de autenticacion', async () => {
    signIn.mockRejectedValueOnce(new Error('Credenciales inválidas'))
    const user = userEvent.setup()
    render(<LoginPage />)

    await user.type(screen.getByLabelText('Correo electrónico'), 'ana@mikarga.bo')
    await user.type(screen.getByLabelText('Contraseña'), 'mala')
    await user.click(screen.getByRole('button', { name: 'Ingresar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Credenciales inválidas')
  })
})
