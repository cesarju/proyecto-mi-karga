export interface EvidenceLink {
  label: string
  url: string
}

export interface EvidenceSource {
  evidenceUrl: string | null
  signatureUrl: string | null
}

/** Convierte las URLs del detalle en enlaces seguros para la UI. */
export function evidenceLinks(source: EvidenceSource): EvidenceLink[] {
  const links: EvidenceLink[] = []
  if (source.evidenceUrl) {
    links.push({ label: 'Ver evidencia', url: source.evidenceUrl })
  }
  if (source.signatureUrl) {
    links.push({ label: 'Ver firma', url: source.signatureUrl })
  }
  return links
}
