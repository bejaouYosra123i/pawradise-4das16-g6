import { useState } from 'react';
import { Link } from 'react-router-dom';
import ReportActionsMenu from './ReportActionsMenu';
import type { Report } from '../../api/lostFound';
import { StatusBadge } from '../../components/ui';
import { en } from '../../i18n/en';
import { FilterIcon } from './FilterBar';

const statusLabels = en.lost.statusLabel;
const formatDate = (date?: string | null) => {
  if (!date || Number.isNaN(new Date(date).getTime())) return '';
  const d = new Date(date);
  return `${d.getDate()} ${new Intl.DateTimeFormat('en-GB', { month: 'short' }).format(d)} ${d.getFullYear()}`;
};
const titleCase = (value: string) => value.trim().replace(/\b\w/g, c => c.toUpperCase());
function savedIds(): number[] {
  try {
    const ids: unknown = JSON.parse(localStorage.getItem('pawradise-saved-reports') || '[]');
    return Array.isArray(ids) ? ids.filter((id): id is number => typeof id === 'number') : [];
  } catch { return []; }
}

export default function ReportCard({ report: r, onOpen, onEdit, onDelete, onSaved }: {
  report: Report & { distanceKm?: number }; onOpen: () => void; onEdit: () => void; onDelete: () => void; onSaved?: (saved: boolean) => void;
}) {
  const [saved, setSaved] = useState(() => savedIds().includes(r.id));
  const urgent = !!r.injured || !!r.medicalPriority;
  const deadline = r.medicalDeadline ? new Date(r.medicalDeadline).getTime() : null;
  const hours = deadline === null ? null : Math.max(1, Math.ceil((deadline - Date.now()) / 3600000));
  const species = (r.animalType || '').toLowerCase();
  const chips = [r.animalType, r.breed, r.color].filter((v): v is string => !!v?.trim());
  const date = formatDate(r.reportType === 'LOST' ? r.lostDate : r.foundDate);
  function toggleSaved() {
    const ids = savedIds(), next = saved ? ids.filter(id => id !== r.id) : [...new Set([...ids, r.id])];
    localStorage.setItem('pawradise-saved-reports', JSON.stringify(next));
    setSaved(!saved);
    onSaved?.(!saved);
  }
  return <article className={`pet-card compact-card ${urgent ? 'urgent-card' : ''}`} onClick={onOpen}>
    <div className={`pet-photo ${species.includes('cat') ? 'cat' : 'dog'}`}>
      {r.photoUrl ? <img src={r.photoUrl.startsWith('/lost-found/') ? `/api${r.photoUrl}` : r.photoUrl} alt={r.petName || r.animalType || en.lost.unnamed}/>
        : <span className="species-art" aria-hidden="true">{species.includes('cat') ? '🐱' : '🐶'}</span>}
      <span className={`type-pill ${r.reportType.toLowerCase()}`}>{r.reportType}</span>
      <button type="button" className="save-heart" aria-label={saved ? en.lost.unsave : en.lost.save} aria-pressed={saved} onClick={e => { e.stopPropagation(); toggleSaved(); }}>{saved ? '♥' : '♡'}</button>
      {urgent && <span className="card-urgent">{r.injured ? 'Injured' : 'Priority'}</span>}
    </div>
    <div className="pet-card-body">
      <div className="card-title-row"><h2><Link to={`/perdus/${r.id}`} onClick={e => {
        e.stopPropagation();
        if (!e.ctrlKey && !e.metaKey && !e.shiftKey && !e.altKey) { e.preventDefault(); onOpen(); }
      }}>{r.petName || en.lost.unnamed}</Link></h2>
        <ReportActionsMenu report={r} onEdit={onEdit} onDelete={onDelete}/>
      </div>
      <div className="card-meta"><span><FilterIcon name="map"/>{r.city || en.lost.unknown}{r.distanceKm !== undefined ? ` · ${r.distanceKm.toFixed(1)} km` : ''}</span>{date && <time>{date}</time>}</div>
      {chips.length > 0 && <div className="card-info-chips">{chips.map((v, i) => <span key={`${v}-${i}`}>{titleCase(v)}</span>)}</div>}
      {r.description?.trim() && <p className="card-description">{r.description}</p>}
      <div className="card-footer"><div className="card-footer-status"><StatusBadge status={r.status} label={statusLabels[r.status]}/>
        {hours !== null && deadline !== null && Number.isFinite(deadline) && <span className="card-deadline"><span aria-hidden="true">◷</span> {deadline <= Date.now() ? 'Vet check overdue' : `Vet check in ${hours}h`}</span>}</div>
        <button type="button" className="card-details" onClick={e => { e.stopPropagation(); onOpen(); }}>{en.lost.details} →</button>
      </div>
    </div>
  </article>;
}
