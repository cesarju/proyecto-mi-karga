export type CsvValue = string | number | null | undefined

/** Todas las celdas van entre comillas; las comillas internas se duplican. */
export function csvCell(value: CsvValue): string {
  const text = value === null || value === undefined ? '' : String(value)
  return `"${text.replace(/"/g, '""')}"`
}

export function toCsv(rows: readonly (readonly CsvValue[])[], delimiter = ';'): string {
  return rows.map((row) => row.map(csvCell).join(delimiter)).join('\r\n')
}

/** BOM UTF-8 para que Excel interprete correctamente los acentos en espanol. */
export function csvWithBom(
  rows: readonly (readonly CsvValue[])[],
  delimiter = ';',
): string {
  return `\uFEFF${toCsv(rows, delimiter)}`
}
