import { describe, expect, it } from 'vitest'

import { csvCell, csvWithBom, toCsv } from './csv'

describe('exportacion CSV', () => {
  it('escapea comillas, delimitadores y saltos de linea', () => {
    expect(csvCell('O "Ana"')).toBe('"O ""Ana"""')
    expect(csvCell('a;b,c\nd')).toBe('"a;b,c\nd"')
    expect(csvCell(null)).toBe('""')
    expect(csvCell(12.5)).toBe('"12.5"')
  })

  it('usa punto y coma y CRLF entre filas', () => {
    expect(
      toCsv([
        ['Nombre', 'Total'],
        ['Álvarez; Pérez', 3],
      ]),
    ).toBe('"Nombre";"Total"\r\n"Álvarez; Pérez";"3"')
  })

  it('anade BOM UTF-8 para Excel', () => {
    const csv = csvWithBom([['Conductor'], ['José']])
    expect(csv.charCodeAt(0)).toBe(0xfeff)
    expect(csv).toContain('"José"')
  })
})
