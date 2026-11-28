import 'leaflet/dist/leaflet.css'
import './styles.css'

import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'

import { App } from './App'
import { AuthProvider } from './auth/AuthProvider'

const container = document.getElementById('root')
if (!container) throw new Error('No se encontró el elemento #root.')

createRoot(container).render(
  <StrictMode>
    <AuthProvider>
      <App />
    </AuthProvider>
  </StrictMode>,
)
