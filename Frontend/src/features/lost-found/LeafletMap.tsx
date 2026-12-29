import { useEffect } from 'react';
import type { ReactNode } from 'react';
import { CircleMarker, MapContainer, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

export type Point = { latitude: number; longitude: number };
const tunis: [number, number] = [36.8065, 10.1815];
function ClickPoint({ value, onChange, interactive }: { value: Point | null; onChange?: (p: Point) => void; interactive: boolean }) {
  useMapEvents({ click(e) { if (interactive) onChange?.({ latitude: e.latlng.lat, longitude: e.latlng.lng }); } });
  const map = useMap();
  useEffect(() => { if (value) map.setView([value.latitude, value.longitude], Math.max(14, map.getZoom())); }, [map, value]);
  return value ? <CircleMarker center={[value.latitude, value.longitude]} radius={10} pathOptions={{ color: '#ed6200', fillColor: '#ed6200', fillOpacity: .85 }} /> : null;
}
export default function LeafletMap({ value, onChange, className = '', interactive = true, children }: { value: Point | null; onChange?: (p: Point) => void; className?: string; interactive?: boolean; children?: ReactNode }) {
  return <MapContainer className={`leaflet-map ${className}`} center={value ? [value.latitude, value.longitude] : tunis} zoom={value ? 14 : 11} scrollWheelZoom={interactive} dragging={interactive} doubleClickZoom={interactive}>
    <TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
    <ClickPoint value={value} onChange={onChange} interactive={interactive} />{children}
  </MapContainer>;
}
