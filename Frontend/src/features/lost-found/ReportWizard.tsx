import { useEffect, useMemo, useState } from 'react';
import { useCurrentUser } from '../../hooks/useCurrentUser';
import { en } from '../../i18n/en';
import type { FoundInput, LostInput, Report } from '../../api/lostFound';
import LeafletMap, { type Point } from './LeafletMap';
import PhotoUpload from './PhotoUpload';
import { photoPreview } from './photoPreviews';
import BreedCombobox from './BreedCombobox';

type Kind = 'LOST' | 'FOUND';
type Draft = { animalType: string; breed: string; customBreed: string; petName: string; animalId: string; color: string; size: string; city: string; eventDate: string; latitude: number | null; longitude: number | null; photoUrl: string; distinctiveMarks: string; description: string; injured: boolean; injuryDescription: string };
const today = () => new Date().toISOString().slice(0, 10);
const breeds: Record<string, string[]> = {
  Dog: ['Labrador Retriever', 'German Shepherd', 'Golden Retriever', 'French Bulldog', 'Poodle', 'Beagle', 'Border Collie', 'Husky', 'Mixed / Unknown', 'Other (type it)'],
  Cat: ['Domestic Shorthair', 'Persian', 'Siamese', 'Maine Coon', 'British Shorthair', 'Bengal', 'Ragdoll', 'Mixed / Unknown', 'Other (type it)'],
};
const speciesOptions = ['Dog', 'Cat'] as const;
function norm(s?: string | null) { return (s || '').trim().toLowerCase(); }
function speciesKey(value?: string | null) { const v = norm(value); return speciesOptions.find(s => norm(s) === v) || ''; }
function initBreed(animalType?: string | null, breed?: string | null) {
  const key = speciesKey(animalType);
  const options = key ? breeds[key] : [];
  const b = (breed || '').trim();
  if (!b) return { breed: '', customBreed: '' };
  if (options.includes(b)) return { breed: b, customBreed: '' };
  return { breed: 'Other (type it)', customBreed: b };
}

export default function ReportWizard({ kind, report, pending, onSubmit }: { kind: Kind; report?: Report; pending: boolean; onSubmit: (value: LostInput | FoundInput) => void }) {
  const user = useCurrentUser();
  const [step, setStep] = useState(1);
  const [error, setError] = useState('');
  const [address, setAddress] = useState('');
  const [addressResults, setAddressResults] = useState<{ display_name: string; lat: string; lon: string }[]>([]);
  const [pinError, setPinError] = useState('');
  const init = initBreed(report?.animalType, report?.breed);
  const [draft, setDraft] = useState<Draft>({
    animalType: speciesKey(report?.animalType) || (report?.animalType || ''),
    breed: init.breed, customBreed: init.customBreed,
    petName: report?.petName || '', animalId: report?.animalId ? String(report.animalId) : '',
    color: report?.color || '', size: report?.size || '', city: report?.city || '',
    eventDate: report?.reportType === 'LOST' ? (report.lostDate || today()) : (report?.foundDate || today()),
    latitude: report?.latitude ?? null, longitude: report?.longitude ?? null,
    photoUrl: report?.photoUrl || '', distinctiveMarks: report?.distinctiveMarks || '',
    description: report?.description || '', injured: !!report?.injured, injuryDescription: report?.medicalAlert || '',
  });
  const point: Point | null = draft.latitude !== null && draft.longitude !== null ? { latitude: draft.latitude, longitude: draft.longitude } : null;
  const breedOptions = useMemo(() => breeds[speciesKey(draft.animalType)] || [], [draft.animalType]);
  const set = <K extends keyof Draft>(key: K, value: Draft[K]) => setDraft(v => ({ ...v, [key]: value }));
  useEffect(() => { if (address.trim().length < 3) { setAddressResults([]); return; } const timer = setTimeout(() => { void fetch(`https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&q=${encodeURIComponent(address)}`, { headers: { 'Accept-Language': 'en-GB' } }).then(r => { if (!r.ok) throw new Error(); return r.json(); }).then(setAddressResults).catch(() => setPinError(en.lost.geocodeError)); }, 500); return () => clearTimeout(timer); }, [address]);
  async function reverse(p: Point) { set('latitude', p.latitude); set('longitude', p.longitude); setPinError(''); try { const r = await fetch(`https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${p.latitude}&lon=${p.longitude}`, { headers: { 'Accept-Language': 'en-GB' } }); if (!r.ok) throw new Error(); const v = await r.json(); set('city', v.address?.city || v.address?.town || v.address?.village || v.address?.county || ''); } catch { setPinError(en.lost.pinError); } }
  function next() {
    setError('');
    if (step === 1 && !draft.animalType) { setError(en.lost.animalRequired); return; }
    if (step === 1 && draft.breed === 'Other (type it)' && !draft.customBreed.trim()) { setError(en.wizard.breedOtherRequired); return; }
    if (step === 2) { if (!draft.city.trim()) { setError(en.lost.cityRequired); return; } if (!draft.eventDate || draft.eventDate > today()) { setError(en.lost.dateFuture); return; } }
    setStep(s => Math.min(4, s + 1));
  }
  function submit() {
    if (!user.userId) { setError('Please sign in to submit a report.'); return; }
    const finalBreed = draft.breed === 'Other (type it)' ? draft.customBreed.trim() : (draft.breed === 'Mixed / Unknown' ? 'Mixed / Unknown' : draft.breed);
    const common = { reporterId: user.userId, animalType: draft.animalType, breed: finalBreed || null, color: draft.color || null, size: draft.size || null, city: draft.city, latitude: draft.latitude, longitude: draft.longitude, photoUrl: draft.photoUrl || null, distinctiveMarks: draft.distinctiveMarks || null, description: [draft.description, draft.injured && kind === 'FOUND' ? draft.injuryDescription : ''].filter(Boolean).join('\n\n') || null };
    if (kind === 'LOST') onSubmit({ ...common, animalId: draft.animalId ? Number(draft.animalId) : null, petName: draft.petName.trim() || null, lostDate: draft.eventDate, medicalPriority: draft.injured, medicalAlert: draft.injured ? (draft.injuryDescription || null) : null } as LostInput);
    else onSubmit({ ...common, animalId: draft.animalId ? Number(draft.animalId) : null, petName: draft.petName.trim() || null, foundDate: draft.eventDate, injured: draft.injured } as FoundInput);
  }
  return <div className="report-wizard"><div className="wizard-content"><div className="wizard-progress" aria-label={`${en.lost.stepAnimal}, ${en.lost.stepLocation}, ${en.lost.stepDetails}, ${en.lost.review}`}><div style={{ width: `${step * 25}%` }} /></div><ol className="wizard-steps">{[en.lost.stepAnimal, en.lost.stepLocation, en.lost.stepDetails, en.lost.review].map((x, i) => <li className={step === i + 1 ? 'active' : step > i + 1 ? 'complete' : ''} key={x}>{i + 1}. {x}</li>)}</ol>
    {error && <p role="alert" className="field-error">{error}</p>}
    {step === 1 && <section aria-label={en.lost.stepAnimal}><h2>{en.lost.stepAnimal}</h2>
      <fieldset className="species-picker species-picker-2"><legend>{en.lost.chooseSpecies}</legend>{speciesOptions.map((s, i) => <button type="button" key={s} aria-pressed={norm(draft.animalType) === norm(s)} onClick={() => { set('animalType', s); set('breed', ''); set('customBreed', ''); }}><span aria-hidden="true" className="species-art">{['🐕', '🐈'][i]}</span>{s}</button>)}<p className="muted species-note">{en.wizard.speciesNote}</p></fieldset>
      <BreedCombobox value={draft.breed} options={breedOptions} disabled={!speciesKey(draft.animalType)} onChange={v=>{set('breed',v);if(v!=='Other (type it)')set('customBreed','')}}/>
      {draft.breed === 'Other (type it)' && <label className="form-field">{en.wizard.otherBreed}<input aria-label={en.wizard.otherBreed} value={draft.customBreed} onChange={e => set('customBreed', e.target.value)} placeholder={en.wizard.otherBreedPlaceholder} /></label>}
      <label className="form-field">{kind === 'LOST' ? "Your pet's name (optional)" : en.wizard.nameFound}<input value={draft.petName} onChange={e => set('petName', e.target.value)} placeholder={kind === 'LOST' ? en.wizard.namePlaceholderLost : en.wizard.namePlaceholderFound} /></label>
      <fieldset><legend>{en.lost.color}</legend><div className="color-swatches">{en.wizard.colors.map((c, i) => <button type="button" className={`color-swatch swatch-${i}`} aria-label={c} aria-pressed={draft.color === c} key={c} onClick={() => set('color', c)}><span>{c}</span></button>)}</div></fieldset><fieldset><legend>{en.lost.size}</legend><div className="size-segments">{en.wizard.sizes.map(x => <button type="button" aria-pressed={draft.size === x} key={x} onClick={() => set('size', x)}>{x}</button>)}</div></fieldset>
      <details className="wizard-advanced"><summary>Advanced (optional)</summary><label className="form-field">{en.wizard.animalId}<input inputMode="numeric" value={draft.animalId} onChange={e => set('animalId', e.target.value.replace(/\D/g, ''))}/><small>{en.wizard.animalIdHelp}</small></label></details>
    </section>}
    {step === 2 && <section aria-label={en.lost.stepLocation}><h2>{en.lost.stepLocation}</h2><label className="form-field">{en.lost.addressSearch}<input value={address} onChange={e => setAddress(e.target.value)} placeholder={en.lost.addressPlaceholder} /></label>{addressResults.length > 0 && <ul className="address-results">{addressResults.map(x => <li key={`${x.lat}-${x.lon}`}><button type="button" onClick={() => { setAddressResults([]); void reverse({ latitude: Number(x.lat), longitude: Number(x.lon) }); }}>{x.display_name}</button></li>)}</ul>}<button type="button" className="btn secondary" onClick={() => navigator.geolocation?.getCurrentPosition(p => void reverse({ latitude: p.coords.latitude, longitude: p.coords.longitude }), () => setPinError(en.lost.locationError))}>{en.lost.useLocation}</button><LeafletMap value={point} onChange={p => void reverse(p)} /><p className="muted">{en.lost.mapPick}</p>{pinError && <p role="alert" className="field-error">{pinError}</p>}<label className="form-field">{en.wizard.city}<input required value={draft.city} onChange={e => set('city', e.target.value)} placeholder={en.wizard.cityPlaceholder} /></label><label className="form-field">{kind === 'LOST' ? en.wizard.dateLost : en.wizard.dateFound}<input type="date" max={today()} value={draft.eventDate} onChange={e => set('eventDate', e.target.value)} /></label></section>}
    {step === 3 && <section aria-label={en.lost.stepDetails}><h2>{en.lost.stepDetails}</h2><PhotoUpload value={draft.photoUrl} onChange={v => set('photoUrl', v)} /><label className="form-field">{en.wizard.marks}<textarea maxLength={500} value={draft.distinctiveMarks} onChange={e => set('distinctiveMarks', e.target.value)} /><small>{draft.distinctiveMarks.length}/500</small></label><label className="form-field">{en.wizard.description}<textarea maxLength={1000} value={draft.description} onChange={e => set('description', e.target.value)} placeholder={en.wizard.descriptionPlaceholder} /><small>{draft.description.length}/1000</small></label><label className={`injured-toggle ${draft.injured ? 'on' : ''}`}><input type="checkbox" checked={draft.injured} onChange={e => set('injured', e.target.checked)} />{en.lost.injured}</label>{draft.injured && <label className="form-field">{en.wizard.injuryDescription}<textarea maxLength={1000} value={draft.injuryDescription} onChange={e => set('injuryDescription', e.target.value)} /></label>}<p className="muted">{en.lost.emergency}</p></section>}
    {step === 4 && <section aria-label={en.lost.review}><h2>{en.lost.review}</h2><article className="review-card">{draft.photoUrl && <img src={photoPreview(draft.photoUrl)} alt={en.photo.previewAlt} />}<LeafletMap value={point} interactive={false} /><dl><dt>{en.lost.type}</dt><dd>{draft.animalType || '—'}</dd><dt>{en.lost.breed}</dt><dd>{draft.breed === 'Other (type it)' ? (draft.customBreed || '—') : (draft.breed || '—')}</dd><dt>{kind === 'LOST' ? en.wizard.nameLost : en.wizard.nameFound}</dt><dd>{draft.petName || en.lost.unnamed}</dd><dt>{en.wizard.city}</dt><dd>{draft.city || '—'}</dd><dt>{en.lost.reportDate}</dt><dd>{draft.eventDate || '—'}</dd><dt>{en.wizard.description}</dt><dd>{draft.description || '—'}</dd><dt>{en.wizard.marks}</dt><dd>{draft.distinctiveMarks || '—'}</dd></dl></article></section>}
    </div><div className="wizard-actions">{step > 1 && <button type="button" className="btn secondary" onClick={() => { setError(''); setStep(s => s - 1); }}>{en.common.previous}</button>}{step < 4 ? <button type="button" className="btn primary" onClick={next}>{en.common.next}</button> : <button type="button" className="btn primary" disabled={pending} onClick={submit}>{pending ? en.common.loading : en.lost.submit}</button>}</div>
  </div>;
}
