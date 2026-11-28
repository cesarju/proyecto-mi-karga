interface StateProps {
  label: string
  detail?: string
}

export function LoadingState({ label }: StateProps): JSX.Element {
  return (
    <div className="state" role="status" aria-live="polite">
      <span className="state__spinner" aria-hidden="true" />
      <p>{label}</p>
    </div>
  )
}

export function EmptyState({ label, detail }: StateProps): JSX.Element {
  return (
    <div className="state" role="status">
      <span className="state__icon" aria-hidden="true">
        ◻
      </span>
      <p>{label}</p>
      {detail ? <small>{detail}</small> : null}
    </div>
  )
}

interface ErrorStateProps extends StateProps {
  onRetry?: () => void
}

export function ErrorState({ label, detail, onRetry }: ErrorStateProps): JSX.Element {
  return (
    <div className="state state--error" role="alert">
      <span className="state__icon" aria-hidden="true">
        !
      </span>
      <p>{label}</p>
      {detail ? <small>{detail}</small> : null}
      {onRetry ? (
        <button className="button button--secondary" onClick={onRetry} type="button">
          Reintentar
        </button>
      ) : null}
    </div>
  )
}
