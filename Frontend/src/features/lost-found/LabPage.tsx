import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, get, post, put, request } from '../../api/http';
import { LabResult } from './LabResults';
import { featureChip } from './interserviceUtils';
import { runSetupSteps, type SetupResult } from './labRunner';
import LeafletMap from './LeafletMap';
import { Circle, CircleMarker } from 'react-leaflet';

type Scenario = { id: string; title: string; story: string; services: string[] };
const scenarios: Scenario[] = [
  { id: 'S1', title: 'Medical priority', story: 'A lost pet with a chronic condition receives a critical care deadline.', services: ['VetCare'] },
  { id: 'S2', title: 'Transfer to Adoption', story: 'An unclaimed found pet becomes an adoption listing after the holding period.', services: ['Adoption'] },
  { id: 'M1', title: 'Ownership verification', story: 'Compare owner claims with VetCare, Adoption and submitted evidence.', services: ['VetCare', 'Adoption'] },
  { id: 'M2', title: 'Safe handover', story: 'Check rescue missions and vaccination status before returning an animal.', services: ['Animal Rescue', 'VetCare'] },
  { id: 'A1', title: 'Injured animal referral', story: 'Publish a rescue request and inspect its RabbitMQ event.', services: ['Animal Rescue', 'RabbitMQ'] },
  { id: 'A2', title: 'Adoption completed', story: 'Approval publishes an event that closes the Lost & Found report.', services: ['Adoption', 'RabbitMQ'] },
  { id: 'A3', title: 'Lost pet hot zone', story: 'Nearby sightings trigger a cooldown protected rescue alert.', services: ['Animal Rescue', 'RabbitMQ'] },
];
const healthPaths = [['Lost & Found', '/lost-found/actuator/health'], ['VetCare', '/vetcare/actuator/health'], ['Adoption', '/adoption/actuator/health'], ['Animal Rescue', '/rescue/actuator/health']] as const;
const animalId = () => 90000 + Math.floor(Math.random() * 9_000_000);
const isoDay = (daysAgo = 0) => { const d = new Date(); d.setDate(d.getDate() - daysAgo); return d.toISOString().slice(0, 10); };
function SightingDot({ point }: { point: { latitude: number; longitude: number } }) {
  return <CircleMarker center={[point.latitude, point.longitude]} radius={7} pathOptions={{ color: '#e26924', fillOpacity: 0.9 }} />;
}
function HotzoneCircle({ latitude, longitude, radius }: { latitude: number; longitude: number; radius: number }) {
  return <Circle center={[latitude, longitude]} radius={radius * 1000} pathOptions={{ color: '#c73535', fillOpacity: 0.12 }} />;
}
function message(error: unknown) { return error instanceof ApiError ? `HTTP ${error.status}: ${error.message}` : error instanceof Error ? error.message : String(error); }
function lastRabbitMessage(value: unknown) { const items = Array.isArray(value) ? value : value && typeof value === 'object' && 'messages' in value && Array.isArray((value as { messages: unknown[] }).messages) ? (value as { messages: unknown[] }).messages : []; const last = items.at(-1); if (!last || typeof last !== 'object' || !('payload' in last)) return null; const payload = (last as { payload: unknown }).payload; if (typeof payload !== 'string') return payload; try { return JSON.parse(payload); } catch { return payload; } }

export default function LabPage() {
  const [health, setHealth] = useState<Record<string, boolean>>({});
  const [selected, setSelected] = useState<Scenario | null>(null);
  const [steps, setSteps] = useState<SetupResult[]>([]);
  const [result, setResult] = useState<unknown>(null);
  const [failure, setFailure] = useState('');
  const [busy, setBusy] = useState(false);
  const [animal, setAnimal] = useState(0);
  const [ids, setIds] = useState<Record<string, number>>({});
  const [urgent, setUrgent] = useState<unknown>(null);
  const [form, setForm] = useState({ petName: 'Rex', species: 'Dog', breed: 'Labrador', color: 'Black', size: 'Large', city: 'Tunis', date: isoDay(), latitude: 36.8065, longitude: 10.1815, identified: true, bloodType: 'A+', allergies: 'chicken', conditions: 'diabetes' });
  const [claims, setClaims] = useState<Record<string, number>>({});
  const [claimResults, setClaimResults] = useState<Record<string, unknown>>({});
  const [sightingPoints, setSightingPoints] = useState<{ latitude: number; longitude: number }[]>([]);
  const [candidate, setCandidate] = useState<number | null>(null);
  const [listing, setListing] = useState<unknown>(null);
  const [s2Days, setS2Days] = useState(40);
  const [foundForm, setFoundForm] = useState({ species: 'Cat', breed: 'Domestic Shorthair', color: 'Black', size: 'Medium', marks: 'White mark on chest', city: 'Sousse', latitude: 35.8256, longitude: 10.6084, description: 'Bleeding puppy found near road' });
  const [zone, setZone] = useState<{ latitude: number; longitude: number; radius: number } | null>(null);

  useEffect(() => {
    let alive = true;
    Promise.all([...healthPaths.map(async ([name, path]) => { try { const v = await get<{ status: string }>(path); return [name, v.status === 'UP'] as const; } catch { return [name, false] as const; } }), (async () => { try { const response = await fetch('/rabbitmq/api/overview'); return ['RabbitMQ', response.ok] as const; } catch { return ['RabbitMQ', false] as const; } })()]).then(values => { if (alive) setHealth(Object.fromEntries(values)); });
    return () => { alive = false; };
  }, []);

  async function prepare(s: Scenario) {
    const id = animalId(); setAnimal(id); setSteps([]); setFailure(''); setResult(null); setBusy(true); setClaims({}); setClaimResults({}); setSightingPoints([]); setCandidate(null); setListing(null); setIds({});
    const created: Record<string, number> = {};
    const run = (label: string, fn: () => Promise<unknown>) => ({ label, run: async () => { const v = await fn(); if (v && typeof v === 'object' && 'id' in v) created[label] = Number((v as { id: number }).id); return v; } });
    const queue = s.id === 'A1' ? 'rescue.found-injured' : 'rescue.lostpet-hotzone';
    const vet = (bloodType: string, allergies: string, chronicConditions: string) => post('/vetcare/api/vetcare/medical-records', { animalId: id, bloodType, allergies, chronicConditions });
    const found = (days: number, injured = false) => post<{ id: number }>('/lost-found/api/found-reports', { reporterId: 'lab-user', animalType: s.id === 'S2' ? foundForm.species : 'Dog', breed: s.id === 'S2' ? foundForm.breed : 'Labrador', color: s.id === 'S2' ? foundForm.color : 'Black', size: s.id === 'S2' ? foundForm.size : 'Large', distinctiveMarks: s.id === 'S2' ? foundForm.marks : '', foundDate: isoDay(days), city: s.id === 'S2' ? foundForm.city : 'Tunis', latitude: s.id === 'S2' ? foundForm.latitude : 36.81, longitude: s.id === 'S2' ? foundForm.longitude : 10.18, animalId: id, injured, description: injured ? foundForm.description : 'Demo animal for inter-service test' });
    const lost = () => post<{ id: number }>('/lost-found/api/lost-reports', { reporterId: 'lab-user', petName: 'Mimi', animalType: 'Cat', breed: 'Bengal', color: 'Brown', size: 'Medium', lostDate: isoDay(), city: 'Tunis', latitude: 36.80, longitude: 10.18 });
    let setup: Parameters<typeof runSetupSteps>[0] = [];
    if (s.id === 'S1') setup = [run('VetCare medical record', () => vet(form.bloodType, form.allergies, form.conditions))];
    if (s.id === 'S2') setup = [run(`Found report (${s2Days} days ago)`, async () => { const r = await found(s2Days); created.reportId = r.id; return r; })];
    if (s.id === 'M1') setup = [run('VetCare medical record', () => vet('B+', 'pollen', 'epilepsy')), run('Adoption listing', async () => { const r = await post<{ id: number }>('/adoption/api/annonces', { idAnimal: String(id), idRefuge: 'R1', description: 'Demo adopted dog', disponible: true }); created.annonceId = r.id; return r; }), run('Owner candidature', async () => { const r = await post<{ id: number }>(`/adoption/api/annonces/${created.annonceId}/candidatures`, { idCandidat: 'owner1', message: 'I want to adopt this dog' }); created.candidatureId = r.id; return r; }), run('Review candidature', () => request(`/adoption/api/candidatures/${created.candidatureId}/statut?statut=EN_EXAMEN`, { method: 'PATCH' })), run('Approve owner', () => request(`/adoption/api/candidatures/${created.candidatureId}/statut?statut=APPROUVEE`, { method: 'PATCH' })), run('Found report', async () => { const r = await found(0); created.reportId = r.id; return r; })];
    if (s.id === 'M2') setup = [run('VetCare medical record', () => vet('O', 'none', 'none')), run('Rescue request', async () => { const r = await post<{ id: number }>('/rescue/api/rescue/requests', { animalId: id, animalType: 'Dog', reporterName: 'Demo owner', reporterPhone: '21299856', description: 'Injured dog near market', locationAddress: 'Central Market, Tunis', urgencyLevel: 'HIGH' }); created.requestId = r.id; return r; }), run('Rescue mission in progress', () => post('/rescue/api/rescue/missions', { requestId: created.requestId, missionCode: `LAB-${Date.now()}`, animalCondition: 'Injured paw' })), run('Found report', async () => { const r = await found(0); created.reportId = r.id; return r; }), run('Owner claim', async () => { const r = await post<{ id: number }>(`/lost-found/api/reports/${created.reportId}/claims`, { claimantId: 'ownerA', message: 'My dog', evidences: [{ type: 'PHOTO', fileUrl: 'lab-demo.jpg' }] }); created.claimId = r.id; return r; }), run('Accept owner claim', () => put(`/lost-found/api/claims/${created.claimId}/accept`, {}))];
    if (s.id === 'A1' || s.id === 'A3') setup = [run(`Declare ${queue} queue`, () => put(`/rabbitmq/api/queues/%2F/${queue}`, { durable: true })), run('Bind demo queue', () => post(`/rabbitmq/api/bindings/%2F/e/pawradise.events/q/${queue}`, { routing_key: s.id === 'A1' ? 'lostfound.animal.injured' : 'lostfound.lostpet.hotzone' })), ...(s.id === 'A1' ? [run('Create injured found report', async () => { const r = await found(1, true); created.reportId = r.id; return r; })] : [])];
    if (s.id === 'A2') setup = [run('Create found report (40 days ago)', async () => { const r = await found(40); created.reportId = r.id; return r; }), run('Transfer to Adoption', async () => { const r = await post<{ adoptionListingId: number }>(`/lost-found/api/found-reports/${created.reportId}/transfer-to-adoption`, {}); created.annonceId = r.adoptionListingId; return r; })];
    if (s.id === 'A3') setup.push(run('Create lost report', async () => { const r = await lost(); created.reportId = r.id; return r; }));
    try {
      const results = await runSetupSteps(setup, r => setSteps(v => [...v, r]));
      if (results.some(r => !r.ok)) setFailure(results.find(r => !r.ok)?.error || 'Setup failed');
      setIds(created);
    } catch (e) { setFailure(message(e)); }
    finally { setBusy(false); }
  }

  async function runScenario(s: Scenario) {
    setBusy(true); setFailure(''); setResult(null);
    try {
      const reportId = ids.reportId;
      let value: unknown;
      if (s.id === 'S1') { const r = await post<{ id: number }>('/lost-found/api/lost-reports', { reporterId: 'u1', animalId: form.identified ? animal : null, animalType: form.species, petName: form.petName, breed: form.breed, color: form.color, size: form.size, lostDate: form.date, city: form.city, latitude: form.latitude, longitude: form.longitude }); setIds(v => ({ ...v, reportId: r.id })); value = await post(`/lost-found/api/lost-reports/${r.id}/medical-check`, {}); }
      else if (s.id === 'S2') value = await post(`/lost-found/api/found-reports/${reportId}/transfer-to-adoption`, {});
      else if (s.id === 'M1') { value = await get(`/lost-found/api/reports/${reportId}`); }
      else if (s.id === 'M2') { try { value = await put(`/lost-found/api/reports/${reportId}/handover`, {}); } catch (e) { if (e instanceof ApiError && e.status === 409) value = e.body; else throw e; } }
      else if (s.id === 'A1') { await post(`/lost-found/api/found-reports/${reportId}/rescue`, {}); value = await post('/rabbitmq/api/queues/%2F/rescue.found-injured/get', { count: 10, ackmode: 'ack_requeue_true', encoding: 'auto' }); }
      else if (s.id === 'A2') { const c = await post<{ id: number }>(`/adoption/api/annonces/${ids.annonceId}/candidatures`, { idCandidat: 'adopter1', message: 'I want to adopt this dog' }); await request(`/adoption/api/candidatures/${c.id}/statut?statut=EN_EXAMEN`, { method: 'PATCH' }); await request(`/adoption/api/candidatures/${c.id}/statut?statut=APPROUVEE`, { method: 'PATCH' }); let r: unknown; for (let i = 0; i < 10; i++) { r = await get(`/lost-found/api/reports/${reportId}`); if ((r as { status?: string }).status === 'CLOSED') break; await new Promise(resolve => setTimeout(resolve, 1000)); } value = r; }
      else { const sightings = [[36.801, 10.181, 'Near the park'], [36.802, 10.179, 'Near the school'], [36.800, 10.182, 'On the main road']]; for (const [lat, lng, comment] of sightings) await post(`/lost-found/api/reports/${reportId}/sightings`, { observerId: 'lab-observer', latitude: lat, longitude: lng, comment }); value = await post('/rabbitmq/api/queues/%2F/rescue.lostpet-hotzone/get', { count: 10, ackmode: 'ack_requeue_true', encoding: 'auto' }); }
      setResult(s.id === 'A1' || s.id === 'A3' ? { raw: value, message: lastRabbitMessage(value) } : value);
      if (s.id === 'S1') setUrgent(await get('/lost-found/api/lost-reports/urgent'));
    } catch (e) { setFailure(e instanceof ApiError && e.status===503 && s.id==='S2'?'HTTP 503: Adoption service unavailable, nothing changed.':message(e)); if (e instanceof ApiError && e.body) setResult(e.body); }
    finally { setBusy(false); }
  }

  async function prepareM2B() {
    const id = animalId(); setAnimal(id); setBusy(true); setSteps([]); setFailure(''); setResult(null); const created: Record<string, number> = {};
    const run = (label: string, task: () => Promise<unknown>) => ({ label, run: task });
    const sequence = [run('VetCare medical record', () => post('/vetcare/api/vetcare/medical-records', { animalId: id, bloodType: 'A+', allergies: 'none', chronicConditions: 'none' })), run('Overdue core vaccine', () => post('/vetcare/api/vetcare/vaccinations', { animalId: id, vaccineName: 'Distemper', vaccineType: 'core', batchNumber: 'LAB-7', administeredAt: '2025-01-10', nextDueDate: '2026-01-10' })), run('Found report', async () => { const r = await post<{ id: number }>('/lost-found/api/found-reports', { reporterId: 'lab-user', animalType: 'Dog', foundDate: isoDay(), city: 'Tunis', latitude: 36.81, longitude: 10.18, animalId: id }); created.reportId = r.id; return r; }), run('Owner claim', async () => { const r = await post<{ id: number }>(`/lost-found/api/reports/${created.reportId}/claims`, { claimantId: 'ownerB', message: 'My dog', evidences: [{ type: 'PHOTO', fileUrl: 'lab-demo.jpg' }] }); created.claimId = r.id; return r; }), run('Accept owner claim', () => put(`/lost-found/api/claims/${created.claimId}/accept`, {}))];
    try { const results = await runSetupSteps(sequence, r => setSteps(v => [...v, r])); setIds(created); if (results.some(r => !r.ok)) setFailure(results.find(r => !r.ok)?.error || 'Setup failed'); }
    finally { setBusy(false); }
  }

  async function action(task: () => Promise<void>) {
    setBusy(true); setFailure('');
    try { await task(); } catch (e) { setFailure(message(e)); } finally { setBusy(false); }
  }

  function submitDemoClaim(event: FormEvent<HTMLFormElement>, key: string) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    void action(async () => {
      const claim = await post<{ id: number }>(`/lost-found/api/reports/${ids.reportId}/claims`, {
        claimantId: data.get('claimant'), message: data.get('message'), declaredBloodType: data.get('blood'),
        declaredAllergies: data.get('allergies'), declaredConditions: data.get('conditions'),
        evidences: [{ type: data.get('type'), fileUrl: 'lab-demo-evidence' }],
      });
      setClaims(v => ({ ...v, [key]: claim.id }));
    });
  }

  function addDemoSighting(latitude: number, longitude: number, comment: string) {
    void action(async () => {
      await post(`/lost-found/api/reports/${ids.reportId}/sightings`, { observerId: 'lab-observer', latitude, longitude, comment });
      setSightingPoints(v => [...v, { latitude, longitude }]);
    });
  }

  async function readQueue(queue: string) {
    const raw = await post(`/rabbitmq/api/queues/%2F/${queue}/get`, { count: 10, ackmode: 'ack_requeue_true', encoding: 'auto' });
    const payload = lastRabbitMessage(raw);
    if (payload && typeof payload === 'object' && 'centroidLatitude' in payload && 'centroidLongitude' in payload && 'radiusKm' in payload) {
      const p = payload as { centroidLatitude: number; centroidLongitude: number; radiusKm: number };
      setZone({ latitude: p.centroidLatitude, longitude: p.centroidLongitude, radius: p.radiusKm });
    }
    setResult({ raw, message: payload });
  }

  async function adoptionStep(step: 'create' | 'review' | 'approve' | 'poll') {
    await action(async () => {
      if (step === 'create') {
        const c = await post<{ id: number }>(`/adoption/api/annonces/${ids.annonceId}/candidatures`, { idCandidat: 'adopter1', message: 'I want to adopt this dog' });
        setCandidate(c.id);
      } else if (step === 'review' || step === 'approve') {
        await request(`/adoption/api/candidatures/${candidate}/statut?statut=${step === 'review' ? 'EN_EXAMEN' : 'APPROUVEE'}`, { method: 'PATCH' });
      } else {
        let report: { status: string } | null = null;
        for (let i = 0; i < 10; i++) {
          report = await get(`/lost-found/api/reports/${ids.reportId}`);
          setResult(report);
          if (report?.status === 'CLOSED') break;
          await new Promise(resolve => setTimeout(resolve, 1000));
        }
      }
    });
  }

  async function ownerClaimConflict() {
    await action(async () => {
      const report = await post<{ id: number }>('/lost-found/api/found-reports', {
        reporterId: 'lab-user', animalType: 'Dog', city: 'Tunis', foundDate: isoDay(40), latitude: 36.81, longitude: 10.18,
      });
      const transfer = await post<{ adoptionListingId: number }>(`/lost-found/api/found-reports/${report.id}/transfer-to-adoption`, {});
      await post(`/lost-found/api/reports/${report.id}/claims`, { claimantId: 'owner-demo', message: 'My dog', evidences: [{ type: 'PHOTO', fileUrl: 'lab-demo.jpg' }] });
      setResult({ report, adoptionListingId: transfer.adoptionListingId });
      await post(`/adoption/api/annonces/${transfer.adoptionListingId}/candidatures`, { idCandidat: 'adopter-demo', message: 'I want to adopt this dog' });
    });
  }

  const controls = <>
    {selected?.id === 'S1' && <div className="lab-form">
      {(['bloodType', 'allergies', 'conditions'] as const).map(key => <label className="form-field" key={key}>{key === 'bloodType' ? 'Blood type' : key === 'allergies' ? 'Allergies' : 'Chronic conditions'}<input value={form[key]} onChange={e => setForm(v => ({ ...v, [key]: e.target.value }))} /></label>)}
    </div>}
    {selected?.id === 'S2' && <><div className="lab-form">{(['breed', 'color', 'size', 'marks', 'city'] as const).map(key => <label className="form-field" key={key}>{key}<input value={foundForm[key]} onChange={e => setFoundForm(v => ({ ...v, [key]: e.target.value }))} /></label>)}
      <label className="form-field">Species<select value={foundForm.species} onChange={e => setFoundForm(v => ({ ...v, species: e.target.value }))}><option>Cat</option><option>Dog</option></select></label></div>
      <div className="actions"><button className="btn secondary" onClick={() => setS2Days(2)} aria-pressed={s2Days === 2}>Found 2 days ago</button><button className="btn secondary" onClick={() => setS2Days(40)} aria-pressed={s2Days === 40}>Found 40 days ago</button></div></>}
    {selected?.id === 'A1' && <label className="form-field">Injury description<input value={foundForm.description} onChange={e => setFoundForm(v => ({ ...v, description: e.target.value }))} /></label>}
  </>;

  return <section className="module lab-page">
    <header className="module-head"><div><span className="eyebrow">PAWRADISE · Demo / developer tool</span><h1>Inter-service Lab</h1><p>Explore the seven Lost & Found integrations.</p></div></header>
    <div className="health-strip">{[...healthPaths.map(([name]) => name), 'RabbitMQ'].map(name => <span key={name}><i className={health[name] ? 'health-up' : 'health-down'} />{name}</span>)}</div>
    <div className="scenario-grid">{scenarios.map(s => <article className="scenario-card" key={s.id}>
      <div><strong>{s.id}</strong><h2>{s.title}</h2><p>{s.story}</p><div className="service-chips">{s.services.map(featureChip)}</div></div>
      <button className="btn primary" onClick={() => { setSelected(s); setSteps([]); setResult(null); setFailure(''); setIds({}); setAnimal(0); setUrgent(null); }}>Try it</button>
    </article>)}</div>
    {selected && <section className="lab-panel">
      <button className="close-dialog" onClick={() => setSelected(null)} aria-label="Close">×</button>
      <span className="eyebrow">{selected.id}</span><h2>{selected.title}</h2><p>{selected.story}</p>
      <div className="service-chips">{selected.services.map(featureChip)}</div>
      {animal > 0 && <small>Fresh demo animal ID {animal}</small>}
      <div className="lab-columns">
        <section><h3>1. Prepare demo data</h3>{controls}
          <button className="btn secondary" disabled={busy} onClick={() => void prepare(selected)}>Prepare demo data</button>
          {selected.id === 'M2' && <button className="btn secondary" disabled={busy} onClick={() => void prepareM2B()}>Prepare Case B: overdue vaccine</button>}
          <ol className="lab-steps">{steps.map((s, i) => <li key={i} className={s.ok ? 'step-ok' : 'step-failed'}>{s.ok ? '✓' : '✗'} {s.label}{s.ok && s.value && typeof s.value === 'object' && 'id' in s.value ? <small> #{String(s.value.id)}</small> : null}{!s.ok && <small>{s.error}</small>}</li>)}</ol>
          {Object.entries(ids).map(([key, value]) => <small className="lab-id" key={key}>{key} #{value}</small>)}
        </section>
        <section><h3>2. Run the scenario</h3>
          {selected.id === 'S1' && <><div className="lab-form">{(['petName', 'breed', 'color', 'city', 'date'] as const).map(key => <label className="form-field" key={key}>{key.replace(/([A-Z])/g, ' $1')}<input type={key === 'date' ? 'date' : 'text'} value={form[key]} onChange={e => setForm(v => ({ ...v, [key]: e.target.value }))} /></label>)}
            <label className="form-field">Species<select value={form.species} onChange={e => setForm(v => ({ ...v, species: e.target.value }))}><option>Dog</option><option>Cat</option></select></label>
            <label className="form-field">Size<select value={form.size} onChange={e => setForm(v => ({ ...v, size: e.target.value }))}><option>Small</option><option>Medium</option><option>Large</option></select></label>
            {(['latitude', 'longitude'] as const).map(key => <label className="form-field" key={key}>{key}<input type="number" step="any" value={form[key]} onChange={e => setForm(v => ({ ...v, [key]: Number(e.target.value) }))} /></label>)}
            <label className="check-field"><input type="checkbox" checked={form.identified} onChange={e => setForm(v => ({ ...v, identified: e.target.checked }))} />Include animal ID</label></div>
            <button className="btn primary" disabled={busy || !animal} onClick={() => void runScenario(selected)}>Report a lost pet</button>
            <button className="btn secondary" disabled={busy || !ids.reportId} onClick={() => void action(async () => setResult(await post(`/lost-found/api/lost-reports/${ids.reportId}/medical-check`, {})))}>Re-run medical check</button>
            <button className="btn secondary" disabled={busy} onClick={() => void action(async () => setUrgent(await get('/lost-found/api/lost-reports/urgent')))}>Urgent list</button>
          </>}
          {selected.id === 'S2' && <><button className="btn primary" disabled={busy || !ids.reportId} onClick={() => void runScenario(selected)}>Transfer to Adoption</button>
            <button className="btn secondary" disabled={busy || !result || !('adoptionListingId' in Object(result))} onClick={() => void action(async () => { const id = (result as { adoptionListingId: number }).adoptionListingId; setListing(await get(`/adoption/api/annonces/${id}`)); })}>See the listing in Adoption</button></>}
          {selected.id === 'M1' && <><p>Verify the stranger first. Accepting the owner rejects other pending claims.</p><div className="claim-scenarios">{['Stranger', 'Real owner'].map((label, i) => <article className="scenario-card" key={label}><h4>{label}</h4>
            <form onSubmit={e => submitDemoClaim(e, label)}>{[['claimant', i ? 'owner1' : 'stranger9'], ['message', i ? 'My dog' : 'I think this is my dog'], ['blood', i ? 'B+' : 'A-'], ['allergies', i ? 'pollen' : 'none'], ['conditions', i ? 'epilepsy' : 'none']].map(([name, value]) => <label className="form-field" key={name}>{name}<input name={name} defaultValue={value} /></label>)}
              <label className="form-field">Evidence<select name="type" defaultValue={i ? 'MICROCHIP' : 'PHOTO'}>{['PHOTO', 'VIDEO', 'VET_RECORD', 'MICROCHIP', 'INVOICE'].map(t => <option key={t}>{t}</option>)}</select></label>
              <button className="btn primary" disabled={busy || !ids.reportId || !!claims[label]}>Submit claim</button></form>
            <button className="btn secondary" disabled={busy || !claims[label]} onClick={() => void action(async () => { const r = await post(`/lost-found/api/claims/${claims[label]}/verify`, {}); setClaimResults(v => ({ ...v, [label]: r })); })}>Verify</button>
            {claimResults[label] !== undefined && <LabResult value={claimResults[label]} />}</article>)}</div>
            <button className="btn secondary" disabled={!ids.reportId || busy} onClick={() => void runScenario(selected)}>Report status</button></>}
          {selected.id === 'M2' && <><button className="btn primary" disabled={busy || !ids.reportId} onClick={() => void runScenario(selected)}>Hand the animal over</button>
            <button className="btn secondary" disabled={busy || !ids.reportId} onClick={() => void action(async () => { await put(`/lost-found/api/reports/${ids.reportId}/status`, { status: 'RECOVERED' }); })}>Try RECOVERED by hand (expect 409)</button></>}
          {selected.id === 'A1' && <><p>Lost & Found responds immediately and does not wait for Animal Rescue.</p>
            <button className="btn primary" disabled={busy || !ids.reportId} onClick={() => void action(async () => { setResult(await post(`/lost-found/api/found-reports/${ids.reportId}/rescue`, {})); })}>Request rescue</button>
            <button className="btn secondary" disabled={busy} onClick={() => void action(() => readQueue('rescue.found-injured'))}>Show the message in RabbitMQ</button>
            <a href="http://localhost:15672" target="_blank" rel="noreferrer">Open RabbitMQ console</a></>}
          {selected.id === 'A2' && <div className="actions">
            <button className="btn secondary" disabled={busy || !ids.annonceId || !!candidate} onClick={() => void adoptionStep('create')}>1. Create candidature</button>
            <button className="btn secondary" disabled={busy || !candidate} onClick={() => void adoptionStep('review')}>2. Set EN_EXAMEN</button>
            <button className="btn secondary" disabled={busy || !candidate} onClick={() => void adoptionStep('approve')}>3. Set APPROUVEE</button>
            <button className="btn primary" disabled={busy || !ids.reportId} onClick={() => void adoptionStep('poll')}>4. Poll report status</button>
            <button className="btn secondary" disabled={busy} onClick={() => void ownerClaimConflict()}>What if an owner is claiming?</button></div>}
          {selected.id === 'A3' && <><p>Three sightings within 2 km in 24 hours trigger an alert. The cooldown is 12 hours. Sousse is outside the cluster.</p>
            <LeafletMap value={{ latitude: 36.8065, longitude: 10.1815 }} interactive={false}>{sightingPoints.map((p, i) => <SightingDot key={i} point={p} />)}{zone && <HotzoneCircle {...zone} />}</LeafletMap>
            {[[36.801, 10.181, 'Near the park'], [36.802, 10.179, 'Near the school'], [36.800, 10.182, 'On the main road'], [35.8256, 10.6084, 'In Sousse (far)']].map(([lat, lng, label]) => <button key={String(label)} className="btn secondary" disabled={busy || !ids.reportId} onClick={() => addDemoSighting(Number(lat), Number(lng), String(label))}>Sighting {label}</button>)}
            <button className="btn primary" disabled={busy} onClick={() => void action(() => readQueue('rescue.lostpet-hotzone'))}>Check hot zone alert</button></>}
        </section>
      </div>
      {failure && <article className="lab-error" role="alert"><strong>Request failed</strong><p>{failure}</p></article>}
      {urgent !== null && <LabResult value={urgent} />}{listing !== null && <LabResult value={{ report: listing }} />}{result !== null && <LabResult value={result} />}
      <div className="failure-notes"><p>Stop VetCare to see S1 report VETCARE_UNAVAILABLE. Stop Adoption to see S2 return 503. Stop Lost & Found before A2 approval to leave the event in RabbitMQ until the service restarts.</p></div>
    </section>}
  </section>;
}

