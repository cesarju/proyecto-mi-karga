import { describe, expect, it } from 'vitest'

import { evidenceLinks } from './evidence'

describe('mapeo de evidencia', () => {
  it('genera enlaces para evidencia y firma', () => {
    expect(
      evidenceLinks({
        evidenceUrl: 'https://example.com/foto.jpg',
        signatureUrl: 'https://example.com/firma.png',
      }),
    ).toEqual([
      { label: 'Ver evidencia', url: 'https://example.com/foto.jpg' },
      { label: 'Ver firma', url: 'https://example.com/firma.png' },
    ])
  })

  it('omite enlaces ausentes o vacios', () => {
    expect(evidenceLinks({ evidenceUrl: null, signatureUrl: null })).toEqual([])
    expect(evidenceLinks({ evidenceUrl: '', signatureUrl: null })).toEqual([])
  })
})
