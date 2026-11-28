import type { SupabaseClient } from '@supabase/supabase-js'

import { ApiError } from './errors'
import { isRecord, requiredString } from './parse'
import type { DeliveryFilters, ReportBucket } from './types'

export type DashboardRequest =
  | { action: 'session' }
  | { action: 'fleet' }
  | ({ action: 'deliveries' } & DeliveryFilters)
  | { action: 'deliveryDetail'; id: string }
  | { action: 'reportSummary'; from: string; to: string }
  | { action: 'reportPeriods'; from: string; to: string; bucket: ReportBucket }
  | { action: 'driverPerformance'; from: string; to: string }

export interface InvokeResult {
  data: unknown
  error: unknown
}

export type DashboardInvoke = (
  request: DashboardRequest,
  token: string,
) => Promise<InvokeResult>

export interface ApiClient {
  call(request: DashboardRequest, token: string): Promise<unknown>
}

const FUNCTION_NAME = 'dashboard'

/**
 * Adaptador unico hacia Supabase Edge Functions. El token de Firebase se envia
 * en cada peticion para que la funcion valide la sesion y el rol con RLS.
 */
export function createSupabaseInvoke(
  supabase: Pick<SupabaseClient, 'functions'>,
): DashboardInvoke {
  return async (request, token) => {
    const response = await supabase.functions.invoke(FUNCTION_NAME, {
      body: request,
      headers: { Authorization: `Bearer ${token}` },
    })
    return { data: response.data as unknown, error: response.error as unknown }
  }
}

export function createApiClient(invoke: DashboardInvoke): ApiClient {
  return {
    async call(request, token) {
      let result: InvokeResult
      try {
        result = await invoke(request, token)
      } catch (error) {
        throw new ApiError(
          'NETWORK',
          error instanceof Error ? error.message : 'No se pudo conectar.',
        )
      }

      if (result.error) {
        const error = result.error
        const message =
          isRecord(error) && typeof error.message === 'string'
            ? error.message
            : 'No se pudo completar la solicitud.'
        throw new ApiError('FUNCTION_ERROR', message)
      }

      if (isErrorEnvelope(result.data)) {
        const envelope = result.data.error
        throw new ApiError(envelope.code, envelope.message)
      }

      return result.data
    },
  }
}

interface ErrorEnvelope {
  error: { code: string; message: string }
}

export function isErrorEnvelope(value: unknown): value is ErrorEnvelope {
  if (!isRecord(value) || !isRecord(value.error)) return false
  return typeof value.error.code === 'string' && typeof value.error.message === 'string'
}

export function parseErrorEnvelope(value: unknown): ErrorEnvelope {
  if (!isErrorEnvelope(value)) {
    throw new ApiError('INVALID_RESPONSE', 'Respuesta de error inesperada.')
  }
  return {
    error: {
      code: requiredString(value.error.code, 'error.code'),
      message: requiredString(value.error.message, 'error.message'),
    },
  }
}
