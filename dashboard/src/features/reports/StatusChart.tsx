import type { DeliveryStatus } from '../../api/types'
import type { StatusSlice } from '../../domain/reports'

const COLORS: Record<DeliveryStatus, string> = {
  completed: '#2e7d5b',
  pending: '#d99b28',
  partial: '#3977b7',
  failed: '#c0453b',
}

interface StatusChartProps {
  slices: readonly StatusSlice[]
}

export function StatusChart({ slices }: StatusChartProps): JSX.Element {
  const max = Math.max(1, ...slices.map((slice) => slice.value))

  return (
    <div className="card chart-card">
      <h2>Distribución por estado</h2>
      <svg
        viewBox="0 0 320 190"
        className="chart"
        role="img"
        aria-label="Distribución de entregas por estado"
      >
        <line x1="120" y1="8" x2="120" y2="180" stroke="#d6dee5" />
        {slices.map((slice, index) => {
          const y = 24 + index * 40
          const width = Math.round((slice.value / max) * 180)
          return (
            <g key={slice.key}>
              <text x="112" y={y + 12} textAnchor="end" className="chart__label">
                {slice.label}
              </text>
              <rect
                x="120"
                y={y}
                width={width}
                height="22"
                rx="4"
                fill={COLORS[slice.key]}
              />
              <text x={125 + width} y={y + 16} className="chart__value">
                {slice.value}
              </text>
            </g>
          )
        })}
      </svg>
    </div>
  )
}
