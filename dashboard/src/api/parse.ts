import { ApiError } from './errors'

export function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

export function asObject(value: unknown, field = 'respuesta'): Record<string, unknown> {
  if (!isRecord(value)) {
    throw new ApiError('INVALID_RESPONSE', `Se esperaba un objeto en ${field}.`)
  }
  return value
}

export function requiredString(value: unknown, field: string): string {
  if (typeof value !== 'string' || value.trim() === '') {
    throw new ApiError('INVALID_RESPONSE', `Campo inválido: ${field}.`)
  }
  return value
}

export function optionalString(value: unknown, field: string): string | null {
  if (value === null || value === undefined) return null
  if (typeof value !== 'string') {
    throw new ApiError('INVALID_RESPONSE', `Campo inválido: ${field}.`)
  }
  return value
}

export function requiredNumber(value: unknown, field: string): number {
  if (typeof value !== 'number' || !Number.isFinite(value)) {
    throw new ApiError('INVALID_RESPONSE', `Campo numérico inválido: ${field}.`)
  }
  return value
}

export function optionalNumber(value: unknown, field: string): number | null {
  if (value === null || value === undefined) return null
  return requiredNumber(value, field)
}

export function requiredBoolean(value: unknown, field: string): boolean {
  if (typeof value !== 'boolean') {
    throw new ApiError('INVALID_RESPONSE', `Campo booleano inválido: ${field}.`)
  }
  return value
}

export function requiredArray(value: unknown, field: string): unknown[] {
  if (!Array.isArray(value)) {
    throw new ApiError('INVALID_RESPONSE', `Se esperaba una lista en ${field}.`)
  }
  return value
}

export function mapArray<T>(
  value: unknown,
  field: string,
  map: (item: Record<string, unknown>, index: number) => T,
): T[] {
  return requiredArray(value, field).map((item, index) =>
    map(asObject(item, `${field}[${index}]`), index),
  )
}
