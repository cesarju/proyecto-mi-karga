import L from 'leaflet'
import { MapContainer, Marker, Popup, TileLayer } from 'react-leaflet'

import { formatPositionAge, type FleetDriverView } from '../../domain/fleet'

interface FleetMapProps {
  drivers: readonly FleetDriverView[]
}

const NORMAL_ICON = L.divIcon({
  className: 'fleet-marker',
  html: '<span class="fleet-marker__dot"></span>',
  iconSize: [18, 18],
  iconAnchor: [9, 9],
})

const STALE_ICON = L.divIcon({
  className: 'fleet-marker fleet-marker--stale',
  html: '<span class="fleet-marker__dot"></span>',
  iconSize: [18, 18],
  iconAnchor: [9, 9],
})

const DEFAULT_CENTER: [number, number] = [-16.4897, -68.1193]

export function FleetMap({ drivers }: FleetMapProps): JSX.Element {
  const center: [number, number] = drivers.length
    ? [drivers[0].lat, drivers[0].lng]
    : DEFAULT_CENTER

  return (
    <MapContainer center={center} zoom={11} className="fleet-map" scrollWheelZoom>
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      {drivers.map((driver) => (
        <Marker
          key={driver.driverId}
          position={[driver.lat, driver.lng]}
          icon={driver.stale ? STALE_ICON : NORMAL_ICON}
        >
          <Popup>
            <strong>{driver.driverName}</strong>
            <br />
            {driver.plate} · {driver.nextStoreName}
            <br />
            ETA: {driver.eta ?? 'sin ETA'}
            <br />
            {formatPositionAge(driver)}
            {driver.stale ? ' · Ubicación desactualizada' : ''}
          </Popup>
        </Marker>
      ))}
    </MapContainer>
  )
}
