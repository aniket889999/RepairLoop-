import { LocateFixed } from 'lucide-react';
import { useState } from 'react';
import { MapView } from './MapView';

export interface LatLng { lat: number; lng: number }

/** Lets the user share a location by clicking the map or using the browser's geolocation. */
export function LocationPicker({ value, onChange }: { value?: LatLng; onChange: (v?: LatLng) => void }) {
  const [message, setMessage] = useState<string>();
  const locate = () => {
    if (!navigator.geolocation) {
      setMessage('Geolocation is not supported by this browser');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => onChange({ lat: Number(pos.coords.latitude.toFixed(5)), lng: Number(pos.coords.longitude.toFixed(5)) }),
      () => setMessage('Location permission was denied; click on the map instead'),
    );
  };
  return (
    <div className="location-picker">
      <div className="row gap">
        <button type="button" className="btn btn-secondary btn-sm" onClick={locate}><LocateFixed size={14} /> Use my location</button>
        {value && <span className="muted">{value.lat}, {value.lng}</span>}
        {value && <button type="button" className="btn btn-link btn-sm" onClick={() => onChange(undefined)}>Clear</button>}
      </div>
      {message && <p className="field-hint">{message}</p>}
      <MapView height={220} points={value ? [{ id: 'me', lat: value.lat, lng: value.lng, label: 'Your location', kind: 'customer' }] : []}
        onPick={(lat, lng) => onChange({ lat, lng })} />
      <p className="field-hint">Optional. Used only to rank nearby technicians.</p>
    </div>
  );
}
