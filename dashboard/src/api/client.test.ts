import type { SupabaseClient } from '@supabase/supabase-js'
import { describe, expect, it, vi } from 'vitest'

import { createApiClient, createSupabaseInvoke, isErrorEnvelope } from './client'
import { ApiError } from './errors'

describe('cliente de Edge Functions', () => {
  it('envia la funcion, el cuerpo y el token Bearer', async () => {
    const captured: {
      name: string
      body: unknown
      headers: Record<string, string>
    } = { name: '', body: null, headers: {} }
    const supabase = {
      functions: {
        async invoke(
          name: string,
          options: { body: unknown; headers: Record<string, string> },
        ) {
          captured.name = name
          captured.body = options.body
          captured.headers = options.headers
          return { data: { drivers: [] }, error: null }
        },
      },
    } as unknown as SupabaseClient

    const result = await createSupabaseInvoke(supabase)({ action: 'fleet' }, 'token-123')

    expect(captured.name).toBe('dashboard')
    expect(captured.body).toEqual({ action: 'fleet' })
    expect(captured.headers).toEqual({ Authorization: 'Bearer token-123' })
    expect(result.data).toEqual({ drivers: [] })
  })

  it('traduce el sobre de error de la Edge Function', async () => {
    const client = createApiClient(async () => ({
      data: { error: { code: 'FORBIDDEN', message: 'Sin permisos' } },
      error: null,
    }))

    await expect(client.call({ action: 'fleet' }, 'token')).rejects.toMatchObject({
      code: 'FORBIDDEN',
      message: 'Sin permisos',
    })
    await expect(client.call({ action: 'fleet' }, 'token')).rejects.toBeInstanceOf(
      ApiError,
    )
  })

  it('traduce errores de transporte y de invoke', async () => {
    const network = createApiClient(async () => {
      throw new Error('sin red')
    })
    await expect(network.call({ action: 'fleet' }, 'token')).rejects.toMatchObject({
      code: 'NETWORK',
      message: 'sin red',
    })

    const invokeError = createApiClient(async () => ({
      data: null,
      error: { message: 'fallo 500' },
    }))
    await expect(invokeError.call({ action: 'fleet' }, 'token')).rejects.toMatchObject({
      code: 'FUNCTION_ERROR',
      message: 'fallo 500',
    })
  })

  it('reconoce solo sobres de error validos', () => {
    expect(isErrorEnvelope({ error: { code: 'X', message: 'Y' } })).toBe(true)
    expect(isErrorEnvelope({ error: { code: 'X' } })).toBe(false)
    expect(isErrorEnvelope({ drivers: [] })).toBe(false)
  })

  it('propaga la respuesta correcta cuando no hay error', async () => {
    const client = createApiClient(
      vi.fn(async () => ({ data: { ok: true }, error: null })),
    )
    await expect(client.call({ action: 'session' }, 'token')).resolves.toEqual({
      ok: true,
    })
  })
})
