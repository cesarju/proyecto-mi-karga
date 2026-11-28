import type { ReportPeriod } from '../../api/types'

interface PeriodsChartProps {
  periods: readonly ReportPeriod[]
}

const WIDTH = 640
const HEIGHT = 240
const PAD_X = 40
const PAD_Y = 24

export function PeriodsChart({ periods }: PeriodsChartProps): JSX.Element {
  const max = Math.max(1, ...periods.map((period) => period.total))
  const plotHeight = HEIGHT - PAD_Y * 2
  const step = (WIDTH - PAD_X * 2) / Math.max(periods.length, 1)
  const barWidth = Math.max(6, Math.min(18, step / 3))

  return (
    <div className="card chart-card">
      <h2>Entregas por período</h2>
      <svg
        viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
        className="chart chart--wide"
        role="img"
        aria-label="Total de entregas y entregas completadas por período"
      >
        <line
          x1={PAD_X}
          y1={HEIGHT - PAD_Y}
          x2={WIDTH - PAD_X}
          y2={HEIGHT - PAD_Y}
          stroke="#b9c5ce"
        />
        {periods.map((period, index) => {
          const x = PAD_X + index * step + step / 2 - barWidth
          const totalHeight = (period.total / max) * plotHeight
          const completedHeight = (period.completed / max) * plotHeight
          return (
            <g key={`${period.period}-${index}`}>
              <rect
                x={x}
                y={HEIGHT - PAD_Y - totalHeight}
                width={barWidth}
                height={totalHeight}
                rx="3"
                fill="#8bb8dc"
              />
              <rect
                x={x + barWidth + 2}
                y={HEIGHT - PAD_Y - completedHeight}
                width={barWidth}
                height={completedHeight}
                rx="3"
                fill="#2e7d5b"
              />
              <text
                x={x + barWidth}
                y={HEIGHT - PAD_Y + 14}
                textAnchor="middle"
                className="chart__label"
              >
                {period.period.slice(5)}
              </text>
            </g>
          )
        })}
      </svg>
      <p className="chart-legend">
        <span className="legend-dot legend-dot--total" /> Total
        <span className="legend-dot legend-dot--completed" /> Completadas
      </p>
    </div>
  )
}
