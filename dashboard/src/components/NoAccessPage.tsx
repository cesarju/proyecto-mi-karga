import { useAuth } from '../auth/useAuth'

export function NoAccessPage(): JSX.Element {
  const { denial, profile, signOut } = useAuth()

  return (
    <main className="login-page">
      <section className="login-card" aria-labelledby="no-access-title">
        <div className="brand brand--center">MiKarga</div>
        <div className="access-badge">Sin acceso</div>
        <h1 id="no-access-title">No tienes permisos para este panel</h1>
        <p className="muted">
          {denial ?? 'Este panel está disponible solo para los roles admin y logistics.'}
        </p>
        {profile ? <p className="muted">Usuario: {profile.name}</p> : null}
        <button
          className="button button--secondary button--wide"
          type="button"
          onClick={() => void signOut()}
        >
          Cerrar sesión
        </button>
      </section>
    </main>
  )
}
