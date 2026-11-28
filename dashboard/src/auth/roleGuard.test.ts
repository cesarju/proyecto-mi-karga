import { describe, expect, it } from 'vitest'

import { makeSession } from '../test/fixtures'
import { denialMessage, isAuthorizedSession } from './roleGuard'

describe('guard de roles', () => {
  it('permite a admin y logistics activos', () => {
    expect(isAuthorizedSession(makeSession({ role: 'admin' }))).toBe(true)
    expect(isAuthorizedSession(makeSession({ role: 'logistics' }))).toBe(true)
  })

  it('deniega a driver, store y roles desconocidos', () => {
    expect(isAuthorizedSession(makeSession({ role: 'driver' }))).toBe(false)
    expect(isAuthorizedSession(makeSession({ role: 'store' }))).toBe(false)
    expect(isAuthorizedSession(makeSession({ role: 'otro' }))).toBe(false)
  })

  it('deniega a usuarios inactivos aunque tengan rol permitido', () => {
    const inactive = makeSession({ role: 'admin', active: false })
    expect(isAuthorizedSession(inactive)).toBe(false)
    expect(denialMessage(inactive)).toContain('inactivo')
  })

  it('explica el rechazo por rol', () => {
    expect(denialMessage(makeSession({ role: 'driver' }))).toContain('driver')
  })
})
