import { useState, type FormEvent, type ReactNode } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { vetcareApi as api, type Appointment, type MedicalRecord, type VaccinationStatus } from '../../api/vetcare';
import { ConfirmDialog, DataState, Field, Modal, Toast } from '../../components/ui';
import '../lost-found/LostFoundList.css';
import './vetcare.css';

type Tab = 'appointments' | 'records' | 'directory' | 'tools';
type Input = { name: string; label: string; type?: string; required?: boolean; value?: string | number; options?: [string | number, string][]; hint?: string; placeholder?: string };
type Dialog = { title: string; description?: string; inputs: Input[]; run: (v: Record<string, string>) => Promise<unknown> };

function PawMark() {
  return <svg viewBox="0 0 32 32" aria-hidden="true" className="vet-paw-mark"><ellipse cx="16" cy="20" rx="8" ry="6.5"/><ellipse cx="6.5" cy="12" rx="3.4" ry="4.4"/><ellipse cx="13.5" cy="7.5" rx="3.3" ry="4.2"/><ellipse cx="21" cy="7.5" rx="3.3" ry="4.2"/><ellipse cx="27" cy="12" rx="3.4" ry="4.4"/></svg>;
}

function CareToolIllustration({ kind }: { kind: 'estimate' | 'clearance' | 'reminders' }) {
  return <svg className={`vet-tool-illustration ${kind}`} viewBox="0 0 92 72" aria-hidden="true">
    <circle cx="46" cy="36" r="34" fill="#fff2e8"/>
    {kind === 'estimate' && <><path d="M28 15h25l12 12v31H28z" fill="#fff" stroke="#243042" strokeWidth="2.5" strokeLinejoin="round"/><path d="M53 15v13h12" fill="none" stroke="#243042" strokeWidth="2.5"/><path d="M35 36h22M35 43h15" stroke="#243042" strokeWidth="2.5" strokeLinecap="round"/><circle cx="57" cy="53" r="12" fill="#cf5000"/><path d="M58 47c-5-2-8 4-2 6 6 2 3 8-3 5m3-14v16" fill="none" stroke="#fff" strokeWidth="2" strokeLinecap="round"/></>}
    {kind === 'clearance' && <><path d="M46 13 67 21v16c0 13-9 22-21 27-12-5-21-14-21-27V21z" fill="#fff" stroke="#243042" strokeWidth="2.5" strokeLinejoin="round"/><path d="m36 38 7 7 14-15" fill="none" stroke="#cf5000" strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/><circle cx="66" cy="20" r="7" fill="#cf5000"/><path d="m66 16 1.5 3 3.5.5-2.5 2.5.5 3.5-3-1.5-3 1.5.5-3.5-2.5-2.5 3.5-.5Z" fill="#fff"/></>}
    {kind === 'reminders' && <><rect x="25" y="19" width="42" height="39" rx="6" fill="#fff" stroke="#243042" strokeWidth="2.5"/><path d="M25 30h42M35 14v10m22-10v10" stroke="#243042" strokeWidth="3" strokeLinecap="round"/><path d="M35 39h7m7 0h7m-21 9h7" stroke="#cf5000" strokeWidth="3" strokeLinecap="round"/><circle cx="63" cy="52" r="12" fill="#cf5000"/><path d="M63 45v8l5 3" fill="none" stroke="#fff" strokeWidth="2.5" strokeLinecap="round"/></>}
  </svg>;
}

const tabs: [Tab, string][] = [['appointments', 'Appointments'], ['records', 'Medical records'], ['directory', 'Directory'], ['tools', 'Care tools']];
const date = (value?: string) => value ? new Date(value).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' }) : '';
const real = (v?: string) => v && !/^\s*none\s*$/i.test(v) ? v : '';
const label = (v: string) => v.charAt(0) + v.slice(1).toLowerCase().replace('_', ' ');
const optional = (value: string) => value ? Number(value) : null;

function FormDialog({ dialog, onClose, onDone }: { dialog: Dialog; onClose: () => void; onDone: () => void }) {
  const save = useMutation({ mutationFn: dialog.run, onSuccess: onDone });
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    save.mutate(Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>);
  };
  return <Modal title={dialog.title} onClose={onClose} confirmClose>
    <form className="vet-form" onSubmit={submit}>
      <p className="vet-form-intro">{dialog.description || 'Complete the details below.'} <span>Fields marked * are required.</span></p>
      <div className={`vet-form-fields ${dialog.inputs.length > 5 ? 'many-fields' : ''}`}>
        {dialog.inputs.map(i => <Field key={i.name} label={i.label} required={i.required}>
          {i.options ? <select name={i.name} required={i.required}><option value="">Choose an option…</option>{i.options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select> : <input name={i.name} type={i.type || 'text'} required={i.required} defaultValue={i.value} placeholder={i.placeholder} min={i.type === 'number' ? 0 : undefined} step={i.type === 'number' ? 'any' : undefined} autoComplete={i.type === 'email' ? 'email' : i.type === 'tel' ? 'tel' : undefined}/>}
          {i.hint && <small className="vet-field-hint">{i.hint}</small>}
        </Field>)}
      </div>
      {save.isError && <p className="filter-message vet-form-error" role="alert">{save.error.message}</p>}
      <footer className="vet-form-footer"><button className="btn primary vet-submit" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save changes'}</button></footer>
    </form>
  </Modal>;
}

function Card({ title, urgent, children }: { title: string; urgent?: boolean; children: ReactNode }) {
  return <article className={`compact-card ${urgent ? 'urgent-card' : ''}`}>
    <div className="pet-card-body"><div className="card-title-row"><span className="vet-card-paw"><PawMark/></span><h2>{title}</h2></div>{children}</div>
  </article>;
}

export default function VetCarePage() {
  const qc = useQueryClient();
  const [params, setParams] = useSearchParams();
  const tab = tabs.find(([id]) => id === params.get('tab'))?.[0] ?? 'appointments';
  const [q, setQ] = useState('');
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const [confirm, setConfirm] = useState<{ message: string; run: () => Promise<unknown> } | null>(null);
  const [vaccinesFor, setVaccinesFor] = useState<number | null>(null);
  const [result, setResult] = useState<{ title: string; lines: string[] } | null>(null);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);
  const [agendaDate, setAgendaDate] = useState(() => new Date());
  const [agendaView, setAgendaView] = useState<'week' | 'day'>('week');

  const appointments = useQuery({ queryKey: ['vetcare', 'appointments'], queryFn: api.appointments, enabled: tab === 'appointments' });
  const records = useQuery({ queryKey: ['vetcare', 'records'], queryFn: api.records, enabled: tab === 'records' });
  const vaccines = useQuery({ queryKey: ['vetcare', 'vaccines', vaccinesFor], queryFn: () => api.vaccinationStatus(vaccinesFor!), enabled: vaccinesFor !== null });

  const [status, setStatus] = useState('');
  const vets = useQuery({ queryKey: ['vetcare', 'vets'], queryFn: () => api.list('veterinarians'), enabled: tab !== 'tools' });
  const clinics = useQuery({ queryKey: ['vetcare', 'clinics'], queryFn: () => api.list('clinics'), enabled: tab === 'directory' });
  const specialties = useQuery({ queryKey: ['vetcare', 'specialties'], queryFn: () => api.list('specialties'), enabled: tab === 'directory' });
  const links = useQuery({ queryKey: ['vetcare', 'links'], queryFn: () => api.list('veterinarian-specialities'), enabled: tab === 'directory' });
  const rows = (query: { data?: unknown }) => (query.data || []) as any[];
  const pick = (list: any[], name: (x: any) => string): [number, string][] => list.map(x => [x.id, name(x)]);
  const vetName = (v: any) => `Dr ${v.firstName} ${v.lastName}`;
  const form = (title: string, inputs: Input[], run: Dialog['run'], description?: string) => setDialog({ title, inputs, run, description });
  const text = (name: string, lbl: string, required = false): Input => ({ name, label: lbl, required });
  const addClinic = () => form('New clinic', [text('name', 'Clinic name', true), text('description', 'About this clinic'), text('address', 'Street address'), text('city', 'City'), { ...text('phone', 'Phone number'), type: 'tel' }, { ...text('email', 'Email address'), type: 'email' }, text('openingHours', 'Opening hours', false), { name: 'emergencyService', label: 'Emergency service', options: [['true', 'Yes, available'], ['false', 'No']] }],
    v => api.add('clinics', { ...v, emergencyService: v.emergencyService === 'true' }), 'Set up the clinic profile and contact details.');
  const addVet = () => form('New veterinarian', [text('firstName', 'First name', true), text('lastName', 'Last name', true), text('licenseNumber', 'License number', true), { ...text('phone', 'Phone number'), type: 'tel' }, { ...text('email', 'Email address'), type: 'email' }, { name: 'userId', label: 'Linked user ID', type: 'number', hint: 'Optional account identifier.' }, { name: 'status', label: 'Availability status', required: true, options: ['ACTIVE', 'ON_LEAVE', 'INACTIVE'].map(x => [x, label(x)]) }, { name: 'clinic', label: 'Assigned clinic', required: true, options: pick(rows(clinics), c => c.name) }],
    v => api.add('veterinarians', { ...v, userId: optional(v.userId), clinic: { id: Number(v.clinic) } }), 'Add a trusted member to your veterinary team.');
  const addSpecialty = () => form('New specialty', [text('name', 'Name', true), text('description', 'Description')], v => api.add('specialties', v));
  const giveSpecialty = (vet: any) => form(`Specialty of ${vetName(vet)}`, [{ name: 'specialty', label: 'Specialty', required: true, options: pick(rows(specialties), x => x.name) }],
    v => api.add('veterinarian-specialities', { name: rows(specialties).find(x => x.id === Number(v.specialty))?.name, veterinarian: { id: vet.id }, specialty: { id: Number(v.specialty) } }));
  const assign = (a: Appointment) => form('Assign a veterinarian', [{ name: 'vet', label: 'Veterinarian', required: true, options: pick(rows(vets).filter(v => v.status === 'ACTIVE'), vetName) }], v => api.assign(a.id, Number(v.vet)));
  const consult = (a: Appointment) => form('Consultation', [text('diagnosis', 'Diagnosis', true), { name: 'severity', label: 'Severity', required: true, options: ['MILD', 'MODERATE', 'SEVERE', 'CRITICAL'].map(x => [x, label(x)]) }, { name: 'weightKg', label: 'Weight (kg)', type: 'number' }],
    v => api.consult(a.id, { ...v, weightKg: optional(v.weightKg) }));
  const history = (animalId: number) => act.mutate(async () => setResult({ title: `Consultations of animal #${animalId}`, lines: (await api.consultations(animalId)).map((c: any) => `${date(c.appointment.dateTime)}: ${c.diagnosis} (${label(c.severity)}${c.weightKg ? `, ${c.weightKg} kg` : ''})`) }), { onSuccess: () => setToast(null) });
  const remove = (path: string, id: number) => <button className="card-details vet-danger" onClick={() => setConfirm({ message: 'Delete this entry?', run: () => api.remove(path, id) })}>Delete</button>;

  const done = () => {
    setDialog(null);
    setConfirm(null);
    setToast({ message: 'Saved', kind: 'success' });
    void qc.invalidateQueries({ queryKey: ['vetcare'] });
  };
  const act = useMutation({
    mutationFn: (run: () => Promise<unknown>) => run(),
    onSuccess: done,
    onError: (e: Error) => { setConfirm(null); setToast({ message: e.message, kind: 'error' }); },
  });
  const show = async (title: string, run: () => Promise<string[]>) => {
    const lines = await run();
    setResult({ title, lines });
  };

  const book = () => setDialog({ title: 'Book from a rescue request', description: 'Connect an incoming rescue request with a veterinary visit.', inputs: [
    { name: 'rescueRequestId', label: 'Rescue request ID', type: 'number', required: true, hint: 'Find this ID on the rescue request.' },
    { name: 'ownerId', label: 'Owner ID', type: 'number', hint: 'Optional when the request already includes an owner.' },
    { name: 'dateTime', label: 'Preferred date and time', type: 'datetime-local', hint: 'Leave blank for urgent cases.' },
    { name: 'reason', label: 'Visit notes', placeholder: 'What care does this animal need?' },
  ], run: v => api.bookFromRequest({ rescueRequestId: Number(v.rescueRequestId), ownerId: optional(v.ownerId), dateTime: v.dateTime || null, reason: v.reason || null }) });
  const postRescue = () => setDialog({ title: 'Schedule post-rescue care', description: 'Create the follow-up appointment linked to a rescue mission.', inputs: [
    { name: 'missionId', label: 'Rescue mission ID', type: 'number', required: true, hint: 'Enter the mission number from Animal Rescue.' },
  ], run: v => api.careFromMission(Number(v.missionId)) });
  const reschedule = (a: Appointment) => setDialog({ title: 'Reschedule appointment', inputs: [
    { name: 'dateTime', label: 'New date and time', type: 'datetime-local', required: true },
  ], run: v => api.reschedule(a.id, v.dateTime) });
  const editRecord = (r?: MedicalRecord) => setDialog({ title: r ? 'Edit medical record' : 'New medical record', inputs: [
    ...(r ? [] : [{ name: 'animalId', label: 'Animal ID', type: 'number', required: true }]),
    { name: 'bloodType', label: 'Blood type', value: r?.bloodType },
    { name: 'allergies', label: 'Allergies', value: r?.allergies },
    { name: 'chronicConditions', label: 'Chronic conditions', value: r?.chronicConditions },
  ], run: v => r ? api.updateRecord(r.id, v) : api.createRecord({ ...v, animalId: Number(v.animalId) }) });
  const vaccinate = (animalId: number) => setDialog({ title: `Vaccinate animal #${animalId}`, inputs: [
    { name: 'vaccineName', label: 'Vaccine name', required: true },
    { name: 'vaccineType', label: 'Vaccine type' },
    { name: 'batchNumber', label: 'Batch number' },
    { name: 'administeredAt', label: 'Administered on', type: 'date', required: true },
    { name: 'nextDueDate', label: 'Next due date', type: 'date' },
  ], run: v => api.addVaccination({ ...v, animalId, nextDueDate: v.nextDueDate || null }) });

  const estimate = () => setDialog({ title: 'Estimate a treatment', inputs: [
    { name: 'animalId', label: 'Animal ID', type: 'number', required: true },
    { name: 'shelterId', label: 'Shelter ID', required: true },
    { name: 'product', label: 'Product', required: true },
    { name: 'quantity', label: 'Quantity', type: 'number', required: true, value: 1 },
  ], run: v => show('Treatment estimate', async () => {
    const e = await api.estimate({ animalId: Number(v.animalId), shelterId: v.shelterId, items: [{ product: v.product, quantity: Number(v.quantity) }] });
    return [
      ...e.lines.map(l => `${l.quantity} × ${l.productName || l.requested}: ${l.available ? l.lineTotal : 'not available'}`),
      `Total cost: ${e.totalCost}`, `Available funds: ${e.availableFunds}`,
      e.feasible ? 'The treatment can be funded.' : `Not feasible. Shortfall: ${e.shortfall}`,
    ];
  }) });
  const clearance = () => setDialog({ title: 'Check adoption clearance', inputs: [
    { name: 'annonceId', label: 'Adoption listing ID', type: 'number', required: true },
  ], run: v => show('Adoption clearance', async () => {
    const c = await api.clearance(Number(v.annonceId));
    return [`Animal #${c.animalId}: ${c.cleared ? 'cleared for adoption' : 'not cleared'}`, ...c.blockers.map(b => `Blocker: ${b}`), ...c.warnings.map(w => `Warning: ${w}`)];
  }) });
  const reminders = () => act.mutate(async () => show('Vaccine reminders', async () => [`Reminders sent: ${(await api.runReminders()).remindersPublished}`]));

  const match = (...values: unknown[]) => values.join(' ').toLowerCase().includes(q.trim().toLowerCase());
  const shownAppointments = ((appointments.data || []) as Appointment[]).filter(a => match(a.animalId, a.reason, a.status)).filter(a => !status || a.status === status).sort((a, b) => {
    const now = new Date().toISOString();
    const past = Number(a.dateTime < now) - Number(b.dateTime < now);
    return past || (a.dateTime < now ? b.dateTime.localeCompare(a.dateTime) : a.dateTime.localeCompare(b.dateTime));
  });
  const shownRecords = ((records.data || []) as MedicalRecord[]).filter(r => match(r.animalId, r.bloodType, r.allergies, r.chronicConditions));
  const startOfWeek = (value: Date) => { const d = new Date(value); d.setHours(0, 0, 0, 0); d.setDate(d.getDate() - ((d.getDay() + 6) % 7)); return d; };
  const weekStart = startOfWeek(agendaDate);
  const agendaDays = agendaView === 'day' ? [new Date(agendaDate)] : Array.from({ length: 7 }, (_, i) => { const d = new Date(weekStart); d.setDate(d.getDate() + i); return d; });
  const dayKey = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  const apptDay = (value: string) => dayKey(new Date(value));
  const moveAgenda = (amount: number) => setAgendaDate(current => { const d = new Date(current); d.setDate(d.getDate() + amount * (agendaView === 'week' ? 7 : 1)); return d; });
  const agendaLabel = agendaView === 'week'
    ? `${weekStart.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })} – ${new Date(weekStart.getFullYear(), weekStart.getMonth(), weekStart.getDate() + 6).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })}`
    : agendaDate.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  const todayKey = dayKey(new Date());
  const todayCount = ((appointments.data || []) as Appointment[]).filter(a => apptDay(a.dateTime) === todayKey && a.status !== 'CANCELLED').length;
  const upcomingCount = ((appointments.data || []) as Appointment[]).filter(a => a.dateTime >= new Date().toISOString() && ['SCHEDULED', 'CONFIRMED'].includes(a.status)).length;
  const calendarAppointments = shownAppointments.filter(a => agendaDays.some(d => apptDay(a.dateTime) === dayKey(d)) && a.status !== 'CANCELLED');
  const query = tab === 'records' ? records : appointments;
  const empty = tab === 'records' ? !shownRecords.length : !shownAppointments.length;

  return <section className="module lost-found-page vetcare-page">
    <header className="module-head">
      <div><span className="eyebrow"><PawMark/> PAWRADISE · Health and care</span><h1>VetCare</h1><p>Appointments, medical records and vaccinations for every animal.</p></div>
      <div className="page-header-action">
        {tab === 'appointments' && <><button className="btn secondary" onClick={postRescue}>Post-rescue care</button><button className="btn primary" onClick={book}>Book appointment</button></>}
        {tab === 'records' && <button className="btn primary" onClick={() => editRecord()}>New medical record</button>}
        {tab === 'directory' && <><button className="btn secondary" onClick={addSpecialty}>New specialty</button><button className="btn secondary" onClick={addClinic}>New clinic</button><button className="btn primary" onClick={addVet}>New veterinarian</button></>}
      </div>
    </header>
    <div className="filter-bar">
      <div className="filter-controls">
        <div className="filter-segmented" role="tablist">{tabs.map(([id, label]) => <button key={id} role="tab" aria-selected={tab === id} onClick={() => { setQ(''); setParams({ tab: id }); }}>{label}</button>)}</div>
        {tab === 'appointments' && <select aria-label="Status" value={status} onChange={e => setStatus(e.target.value)}><option value="">All statuses</option>{['SCHEDULED', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].map(x => <option key={x} value={x}>{label(x)}</option>)}</select>}
        {(tab === 'appointments' || tab === 'records') && <label className="filter-search"><input aria-label="Search" placeholder={tab === 'records' ? 'Search by animal ID or condition' : 'Search by animal ID or reason'} value={q} onChange={e => setQ(e.target.value)}/></label>}
      </div>
    </div>
    {tab === 'directory' ? <div className="report-grid">
      {[vets, clinics, specialties].some(x => x.isError) && <p role="alert">Could not load the directory.</p>}
      {rows(vets).map(v => <Card key={`v${v.id}`} title={vetName(v)}><p className="card-description">{v.clinic.name} · {label(v.status)} · {v.licenseNumber}</p>
        <div className="card-info-chips">{rows(links).filter(l => l.veterinarian.id === v.id).map(l => <span key={l.id}>{l.specialty.name}</span>)}</div>
        <div className="vet-actions"><button className="card-details" onClick={() => giveSpecialty(v)}>Add specialty</button>{remove('veterinarians', v.id)}</div></Card>)}
      {rows(clinics).map(c => <Card key={`c${c.id}`} title={c.name}><p className="card-description">{[c.address, c.city, c.phone, c.openingHours, c.emergencyService && 'Emergency service'].filter(Boolean).join(' · ') || 'Clinic'}</p><div className="vet-actions">{remove('clinics', c.id)}</div></Card>)}
      {rows(specialties).map(x => <Card key={`s${x.id}`} title={x.name}><p className="card-description">{x.description || 'Specialty'}</p><div className="vet-actions">{remove('specialties', x.id)}</div></Card>)}
    </div> : tab === 'tools' ? <div className="report-grid">
      <Card title="Treatment estimate"><div className="vet-tool-card"><CareToolIllustration kind="estimate"/><div><p className="card-description">Compare treatment cost with the shelter’s available funds.</p><button className="card-details" onClick={estimate}>Estimate</button></div></div></Card>
      <Card title="Adoption clearance"><div className="vet-tool-card"><CareToolIllustration kind="clearance"/><div><p className="card-description">Check that an animal is medically ready for adoption.</p><button className="card-details" onClick={clearance}>Check</button></div></div></Card>
      <Card title="Vaccine reminders"><div className="vet-tool-card"><CareToolIllustration kind="reminders"/><div><p className="card-description">Send reminders for vaccines that are due.</p><button className="card-details" disabled={act.isPending} onClick={reminders}>Send reminders</button></div></div></Card>
    </div> : tab === 'appointments' ? <>
      <section className="vet-overview" aria-label="Appointment overview">
        <article><span className="vet-overview-icon">◷</span><div><strong>{todayCount}</strong><span>Appointments today</span></div></article>
        <article><span className="vet-overview-icon">↗</span><div><strong>{upcomingCount}</strong><span>Upcoming appointments</span></div></article>
        <article><span className="vet-overview-icon">✓</span><div><strong>{((appointments.data || []) as Appointment[]).filter(a => a.status === 'COMPLETED').length}</strong><span>Completed visits</span></div></article>
      </section>
      <section className="vet-agenda" aria-label="Appointment calendar">
        <header className="vet-agenda-head">
          <div className="vet-agenda-navigation"><button aria-label="Previous period" onClick={() => moveAgenda(-1)}>‹</button><button className="vet-today" onClick={() => setAgendaDate(new Date())}>Today</button><button aria-label="Next period" onClick={() => moveAgenda(1)}>›</button><h2>{agendaLabel}</h2></div>
          <div className="filter-segmented" role="group" aria-label="Calendar view"><button aria-pressed={agendaView === 'day'} onClick={() => setAgendaView('day')}>Day</button><button aria-pressed={agendaView === 'week'} onClick={() => setAgendaView('week')}>Week</button></div>
        </header>
        {query.isLoading || query.isError ? <div className="vet-state"><DataState loading={query.isLoading} error={query.error?.message} empty={false} onRetry={() => void query.refetch()} /></div> : <div className={`vet-calendar ${agendaView}`}>
          <div className="vet-calendar-corner" />
          {agendaDays.map(d => <div className={`vet-day-head ${dayKey(d) === todayKey ? 'is-today' : ''}`} key={dayKey(d)}><span>{d.toLocaleDateString('en-GB', { weekday: 'short' })}</span><strong>{d.getDate()}</strong><small>{shownAppointments.filter(a => apptDay(a.dateTime) === dayKey(d) && a.status !== 'CANCELLED').length} visits</small></div>)}
          <div className="vet-time-rail">{Array.from({ length: 11 }, (_, i) => <span key={i}>{String(i + 8).padStart(2, '0')}:00</span>)}</div>
          {agendaDays.map(d => <div className="vet-day-column" key={dayKey(d)}>{Array.from({ length: 11 }, (_, i) => <span className="vet-hour-line" key={i} />)}{calendarAppointments.filter(a => apptDay(a.dateTime) === dayKey(d)).map(a => {
            const at = new Date(a.dateTime); const minutes = at.getHours() * 60 + at.getMinutes(); const top = Math.max(0, (minutes - 480) * 1.05); const height = a.status === 'CANCELLED' ? 48 : 54;
            return <button key={a.id} className={`vet-calendar-event ${a.status.toLowerCase()}`} style={{ top, height }} title={`${at.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })} · Animal #${a.animalId} · ${a.reason || 'Appointment'}`} onClick={() => setResult({ title: `Appointment · Animal #${a.animalId}`, lines: [date(a.dateTime), a.reason || 'No reason given', `Status: ${label(a.status)}`, ...(a.veterinarian ? [vetName(a.veterinarian)] : ['No veterinarian assigned'])] })}>
              <strong>{at.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })} · #{a.animalId}</strong><span>{a.reason || 'Appointment'}</span>
            </button>;
          })}</div>)}
        </div>}
      </section>
      <div className="vet-list-heading"><h2>Appointment list</h2><span>{shownAppointments.length} {shownAppointments.length === 1 ? 'visit' : 'visits'}</span></div>
      {empty ? <div className="vet-state"><DataState loading={false} empty onRetry={() => void appointments.refetch()} emptyTitle="No appointments match" emptyText="Try another date, status or search." /></div> : <div className="report-grid">
      {shownAppointments.map(a => <Card key={a.id} title={`Animal #${a.animalId}`}>
        <div className="card-meta"><time>{date(a.dateTime)}</time></div>
        <p className="card-description">{a.reason || 'No reason given'}</p>
        {a.veterinarian && <p className="card-description">{vetName(a.veterinarian)}</p>}
        <div className="card-footer"><span className={`vet-status ${a.status.toLowerCase()}`}>{label(a.status)}</span></div>
        {(a.status === 'SCHEDULED' || a.status === 'CONFIRMED') && <div className="vet-actions">
          <button className="card-details" onClick={() => consult(a)}>Consultation</button><button className="card-details" onClick={() => assign(a)}>Assign vet</button><button className="card-details" onClick={() => reschedule(a)}>Reschedule</button><button className="card-details" onClick={() => act.mutate(() => api.setStatus(a.id, 'complete'))}>Complete</button><button className="card-details" onClick={() => setConfirm({ message: 'Cancel this appointment?', run: () => api.setStatus(a.id, 'cancel') })}>Cancel</button>
        </div>}
      </Card>)}</div>}
    </> : query.isLoading || query.isError || empty ? <div className="vet-state">
      <DataState loading={query.isLoading} error={query.error?.message} empty={empty} onRetry={() => void query.refetch()} emptyTitle={tab === 'records' ? 'No medical records' : 'No appointments'} emptyText="Create one with the button above, or change your search."/>
    </div> : <div className="report-grid">
      {shownRecords.map(r => <Card key={r.id} title={`Animal #${r.animalId}`} urgent={!!real(r.chronicConditions)}>
        <div className="card-info-chips">{r.bloodType && <span>Blood {r.bloodType}</span>}{real(r.allergies) && <span>{r.allergies}</span>}</div>
        <p className="card-description">{real(r.chronicConditions) || 'No chronic conditions'}</p>
        <div className="vet-actions">
          <button className="card-details" onClick={() => history(r.animalId)}>History</button>
          <button className="card-details" onClick={() => setVaccinesFor(r.animalId)}>Vaccines</button>
          <button className="card-details" onClick={() => vaccinate(r.animalId)}>Vaccinate</button>
          <button className="card-details" onClick={() => editRecord(r)}>Edit</button>
          <button className="card-details vet-danger" onClick={() => setConfirm({ message: 'Delete this medical record?', run: () => api.deleteRecord(r.id) })}>Delete</button>
        </div>
      </Card>)}
    </div>}
    {vaccinesFor !== null && <Modal title={`Vaccines of animal #${vaccinesFor}`} onClose={() => setVaccinesFor(null)}>
      {vaccines.isLoading ? <p>Loading…</p> : vaccines.isError ? <p role="alert">{vaccines.error.message}</p> : vaccines.data && <>
        <p>{vaccines.data.upToDate ? 'Up to date' : `Overdue: ${vaccines.data.overdueVaccines.join(', ')}`}</p>
        <ul>{vaccines.data.vaccinations.map((v: VaccinationStatus["vaccinations"][number]) => <li key={v.id}>{v.vaccineName}, given {v.administeredAt}{v.nextDueDate && `, next ${v.nextDueDate}`}</li>)}</ul>
      </>}
    </Modal>}
    {dialog && <FormDialog dialog={dialog} onClose={() => setDialog(null)} onDone={done}/>}
    {result && <Modal title={result.title} onClose={() => setResult(null)}><ul>{result.lines.map((line, i) => <li key={i}>{line}</li>)}</ul></Modal>}
    {confirm && <ConfirmDialog message={confirm.message} onCancel={() => setConfirm(null)} onConfirm={() => act.mutate(confirm.run)}/>}
    {toast && <Toast {...toast} onClose={() => setToast(null)}/>}
  </section>;
}
