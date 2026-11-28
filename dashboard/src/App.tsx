import { useAuth } from './auth/useAuth'
import { AppShell } from './components/AppShell'
import { LoginPage } from './components/LoginPage'
import { NoAccessPage } from './components/NoAccessPage'
import { ErrorState, LoadingState } from './components/States'

export function App(): JSX.Element {
  const { status, error, signOut } = useAuth()

  if (status === 'loading' || status === 'verifying') {
    return (
      <div className="app-loading">
        <LoadingState label="Verificando sesión…" />
      </div>
    )
  }

  if (status === 'signedOut') return <LoginPage />
  if (status === 'denied') return <NoAccessPage />

  if (status === 'error') {
    return (
      <div className="app-loading">
        <ErrorState
          label="No se pudo iniciar el panel"
          detail={error ?? 'Inténtalo de nuevo.'}
        />
        <button
          className="button button--secondary"
          type="button"
          onClick={() => void signOut()}
        >
          Volver a ingresar
        </button>
      </div>
    )
  }

  return <AppShell />
}
