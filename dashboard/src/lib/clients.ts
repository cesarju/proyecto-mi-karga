import { createClient, type SupabaseClient } from '@supabase/supabase-js'
import { initializeApp } from 'firebase/app'
import { getAuth, type Auth } from 'firebase/auth'

import { createApiClient, createSupabaseInvoke } from '../api/client'
import { createDashboardApi, type DashboardApi } from '../api/dashboardApi'
import { ApiError } from '../api/errors'
import { env } from './env'

let firebaseAuth: Auth | null = null
let supabaseClient: SupabaseClient | null = null

export function getFirebaseAuth(): Auth {
  if (!firebaseAuth) {
    if (
      !env.firebaseApiKey ||
      !env.firebaseAuthDomain ||
      !env.firebaseProjectId ||
      !env.firebaseAppId
    ) {
      throw new ApiError(
        'CONFIG',
        'Falta configuración de Firebase en las variables VITE_*.',
      )
    }
    const app = initializeApp({
      apiKey: env.firebaseApiKey,
      authDomain: env.firebaseAuthDomain,
      projectId: env.firebaseProjectId,
      appId: env.firebaseAppId,
    })
    firebaseAuth = getAuth(app)
  }
  return firebaseAuth
}

export function getSupabaseClient(): SupabaseClient {
  if (!supabaseClient) {
    if (!env.supabaseUrl || !env.supabaseAnonKey) {
      throw new ApiError(
        'CONFIG',
        'Falta configuración de Supabase en las variables VITE_*.',
      )
    }
    supabaseClient = createClient(env.supabaseUrl, env.supabaseAnonKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    })
  }
  return supabaseClient
}

export function createDefaultDashboardApi(): DashboardApi {
  return createDashboardApi(createApiClient(createSupabaseInvoke(getSupabaseClient())))
}

/** API de reserva cuando falta configuracion: todas las llamadas fallan. */
export function createUnavailableDashboardApi(reason: string): DashboardApi {
  const fail = <T>(): Promise<T> => Promise.reject(new ApiError('CONFIG', reason))
  return {
    session: fail,
    fleet: fail,
    deliveries: fail,
    deliveryDetail: fail,
    reportSummary: fail,
    reportPeriods: fail,
    driverPerformance: fail,
  }
}
