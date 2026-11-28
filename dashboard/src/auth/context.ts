import { createContext } from 'react'

import type { BoundDashboardApi } from '../api/boundApi'
import type { DashboardRole } from '../api/types'
import type { AuthorizedSession } from './roleGuard'

export type AuthStatus =
  'loading' | 'verifying' | 'signedOut' | 'denied' | 'ready' | 'error'

export interface AuthContextValue {
  status: AuthStatus
  role: DashboardRole | null
  profile: AuthorizedSession | null
  error: string | null
  denial: string | null
  api: BoundDashboardApi
  signIn(email: string, password: string): Promise<void>
  signOut(): Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
