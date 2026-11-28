export class ApiError extends Error {
  readonly code: string

  constructor(code: string, message: string) {
    super(message)
    this.name = 'ApiError'
    this.code = code
  }
}

const AUTH_CODES = new Set([
  'UNAUTHENTICATED',
  'UNAUTHORIZED',
  'SESSION_EXPIRED',
  'INACTIVE',
  'FORBIDDEN',
  '401',
  '403',
])

export function isAuthError(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    (AUTH_CODES.has(error.code.toUpperCase()) || AUTH_CODES.has(error.code))
  )
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  if (error instanceof Error) {
    return new ApiError('UNEXPECTED', error.message || 'Error inesperado.')
  }
  return new ApiError('UNEXPECTED', 'Error inesperado.')
}
