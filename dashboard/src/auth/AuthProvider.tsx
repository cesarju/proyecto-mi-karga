import {
  onAuthStateChanged,
  signInWithEmailAndPassword,
  signOut as firebaseSignOut,
  type User,
} from 'firebase/auth'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'

import { bindDashboardApi, type BoundDashboardApi } from '../api/boundApi'
import type { DashboardApi } from '../api/dashboardApi'
import { ApiError, isAuthError, toApiError } from '../api/errors'
import type { DashboardRole } from '../api/types'
import {
  createDefaultDashboardApi,
  createUnavailableDashboardApi,
  getFirebaseAuth,
} from '../lib/clients'
import { AuthContext, type AuthStatus } from './context'
import { denialMessage, isAuthorizedSession, type AuthorizedSession } from './roleGuard'

export interface AuthProviderProps {
  children: ReactNode
}

export function AuthProvider({ children }: AuthProviderProps): JSX.Element {
  const [status, setStatus] = useState<AuthStatus>('loading')
  const [role, setRole] = useState<DashboardRole | null>(null)
  const [profile, setProfile] = useState<AuthorizedSession | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [denial, setDenial] = useState<string | null>(null)
  const currentUserRef = useRef<User | null>(null)
  const verificationRef = useRef<string | null>(null)

  const signOutInternal = useCallback(async () => {
    try {
      await firebaseSignOut(getFirebaseAuth())
    } catch {
      // Si Firebase ya cerro la sesion no hay nada que hacer.
    }
    currentUserRef.current = null
    setProfile(null)
    setRole(null)
    setError(null)
    setDenial(null)
    setStatus('signedOut')
  }, [])

  const handleAuthFailure = useCallback(
    (failure: ApiError) => {
      const code = failure.code.toUpperCase()
      if (code === 'FORBIDDEN' || code === '403' || code === 'INACTIVE') {
        setDenial('Tu usuario no tiene permisos para acceder al panel web.')
        setRole(null)
        setProfile(null)
        setStatus('denied')
        return
      }
      void signOutInternal()
    },
    [signOutInternal],
  )

  const api = useMemo<BoundDashboardApi>(() => {
    let base: DashboardApi
    try {
      base = createDefaultDashboardApi()
    } catch (configError) {
      base = createUnavailableDashboardApi(toApiError(configError).message)
    }

    const getToken = async (): Promise<string> => {
      const user = currentUserRef.current
      if (!user) {
        throw new ApiError('UNAUTHENTICATED', 'Sesión no iniciada.')
      }
      try {
        return await user.getIdToken()
      } catch {
        void signOutInternal()
        throw new ApiError('SESSION_EXPIRED', 'La sesión expiró. Ingresa de nuevo.')
      }
    }

    return bindDashboardApi(base, getToken, handleAuthFailure)
  }, [handleAuthFailure, signOutInternal])

  const verify = useCallback(
    async (user: User) => {
      if (verificationRef.current === user.uid) return
      verificationRef.current = user.uid
      setStatus('verifying')
      setError(null)
      setDenial(null)

      try {
        // getIdToken() se ejecuta dentro de api.session(); Firebase renueva
        // automaticamente el token cuando esta por vencer.
        const session = await api.session()
        if (isAuthorizedSession(session)) {
          setProfile(session)
          setRole(session.role)
          setStatus('ready')
        } else {
          setProfile(null)
          setRole(null)
          setDenial(denialMessage(session))
          setStatus('denied')
        }
      } catch (verifyError) {
        const failure = toApiError(verifyError)
        const code = failure.code.toUpperCase()
        if (code === 'FORBIDDEN' || code === '403' || code === 'INACTIVE') {
          setDenial('Tu usuario no tiene permisos para acceder al panel web.')
          setStatus('denied')
        } else if (isAuthError(failure)) {
          await signOutInternal()
        } else {
          setError(failure.message)
          setStatus('error')
        }
      } finally {
        verificationRef.current = null
      }
    },
    [api, signOutInternal],
  )

  useEffect(() => {
    try {
      const firebaseAuth = getFirebaseAuth()
      return onAuthStateChanged(firebaseAuth, (user) => {
        if (!user) {
          currentUserRef.current = null
          setProfile(null)
          setRole(null)
          setStatus('signedOut')
          return
        }
        currentUserRef.current = user
        void verify(user)
      })
    } catch (configError) {
      setError(toApiError(configError).message)
      setStatus('error')
      return undefined
    }
  }, [verify])

  const signIn = useCallback(async (email: string, password: string) => {
    setError(null)
    try {
      await signInWithEmailAndPassword(getFirebaseAuth(), email.trim(), password)
    } catch (signInError) {
      throw toApiError(signInError)
    }
  }, [])

  const value = useMemo(
    () => ({
      status,
      role,
      profile,
      error,
      denial,
      api,
      signIn,
      signOut: signOutInternal,
    }),
    [status, role, profile, error, denial, api, signIn, signOutInternal],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
