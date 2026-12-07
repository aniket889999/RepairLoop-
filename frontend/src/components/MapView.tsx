import { CircleMarker, MapContainer, Popup, TileLayer, useMapEvents } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

export interface MapPoint {
  id: string | number;
  lat: number;
  lng: number;
  label: string;
  kind?: 'customer' | 'technician' | 'highlight';
}

const COLORS = { customer: '#2563eb', technician: '#0f766e', highlight: '#d97706' };
const BENGALURU: [number, number] = [12.9716, 77.5946];

/** OpenStreetMap view. Uses circle markers so no marker image assets are needed. */
export function MapView({ points, height = 320, onPick }:
  { points: MapPoint[]; height?: number; onPick?: (lat: number, lng: number) => void }) {
  const center: [number, number] = points.length ? [points[0].lat, points[0].lng] : BENGALURU;
  return (
    <div className="map" style={{ height }}>
      <MapContainer center={center} zoom={11} scrollWheelZoom={false} style={{ height: '100%' }}>
        <TileLayer
          attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
          url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
        />
        {points.map((p) => (
          <CircleMarker key={p.id} center={[p.lat, p.lng]} radius={p.kind === 'customer' ? 9 : 8}
            pathOptions={{ color: COLORS[p.kind ?? 'technician'], fillOpacity: 0.8 }}>
            <Popup>{p.label}</Popup>
          </CircleMarker>
        ))}
        {onPick && <ClickHandler onPick={onPick} />}
      </MapContainer>
    </div>
  );
}

function ClickHandler({ onPick }: { onPick: (lat: number, lng: number) => void }) {
  useMapEvents({ click: (e) => onPick(Number(e.latlng.lat.toFixed(5)), Number(e.latlng.lng.toFixed(5))) });
  return null;
}
