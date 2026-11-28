import type { DashboardRole, SessionInfo } from '../api/types'

export type AuthorizedSession = SessionInfo & {
  role: DashboardRole
  active: true
}

export function isAuthorizedSession(session: SessionInfo): session is AuthorizedSession {
  return (
    session.active === true && (session.role === 'admin' || session.role === 'logistics')
  )
}

export function denialMessage(session: SessionInfo): string {
  if (!session.active) {
    return 'Tu usuario está inactivo. Solicita acceso al administrador.'
  }
  return `El rol «${session.role}» no tiene acceso al panel web.`
}
