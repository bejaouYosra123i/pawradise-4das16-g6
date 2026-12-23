import { useState, type FormEvent, type ReactNode } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { vetcareApi as api, type Appointment, type MedicalRecord, type VaccinationStatus } from '../../api/vetcare';
import { ConfirmDialog, DataState, Field, Modal, StatusBadge, Toast } from '../../components/ui';
import '../lost-found/LostFoundList.css';
import './vetcare.css';

type Tab = 'appointments' | 'records' | 'tools';
type Input = { name: string; label: string; type?: string; required?: boolean; value?: string | number };
type Dialog = { title: string; inputs: Input[]; run: (v: Record<string, string>) => Promise<unknown> };

const tabs: [Tab, string][] = [['appointments', 'Appointments'], ['records', 'Medical records'], ['tools', 'Care tools']];
const date = (value?: string) => value ? new Date(value).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' }) : '';
const optional = (value: string) => value ? Number(value) : null;

function FormDialog({ dialog, onClose, onDone }: { dialog: Dialog; onClose: () => void; onDone: () => void }) {
  const save = useMutation({ mutationFn: dialog.run, onSuccess: onDone });
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    save.mutate(Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>);
  };
  return <Modal title={dialog.title} onClose={onClose} confirmClose>
    <form className="vet-form" onSubmit={submit}>
      {dialog.inputs.map(i => <Field key={i.name} label={i.label} required={i.required}>
        <input name={i.name} type={i.type || 'text'} required={i.required} defaultValue={i.value} min={i.type === 'number' ? 1 : undefined}/>
      </Field>)}
      {save.isError && <p className="filter-message" role="alert">{save.error.message}</p>}
      <button className="btn primary" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save'}</button>
    </form>
  </Modal>;
}

function Card({ title, urgent, children }: { title: string; urgent?: boolean; children: ReactNode }) {
  return <article className={`compact-card ${urgent ? 'urgent-card' : ''}`}>
    <div className="pet-card-body"><div className="card-title-row"><h2>{title}</h2></div>{children}</div>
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

  const appointments = useQuery({ queryKey: ['vetcare', 'appointments'], queryFn: api.appointments, enabled: tab === 'appointments' });
  const records = useQuery({ queryKey: ['vetcare', 'records'], queryFn: api.records, enabled: tab === 'records' });
  const vaccines = useQuery({ queryKey: ['vetcare', 'vaccines', vaccinesFor], queryFn: () => api.vaccinationStatus(vaccinesFor!), enabled: vaccinesFor !== null });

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

  const book = () => setDialog({ title: 'Book from a rescue request', inputs: [
    { name: 'rescueRequestId', label: 'Rescue request ID', type: 'number', required: true },
    { name: 'ownerId', label: 'Owner ID', type: 'number' },
    { name: 'dateTime', label: 'Date and time (optional if urgent)', type: 'datetime-local' },
    { name: 'reason', label: 'Reason' },
  ], run: v => api.bookFromRequest({ rescueRequestId: Number(v.rescueRequestId), ownerId: optional(v.ownerId), dateTime: v.dateTime || null, reason: v.reason || null }) });
  const postRescue = () => setDialog({ title: 'Schedule post-rescue care', inputs: [
    { name: 'missionId', label: 'Rescue mission ID', type: 'number', required: true },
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
  const shownAppointments = ((appointments.data || []) as Appointment[]).filter(a => match(a.animalId, a.reason, a.status)).sort((a, b) => b.dateTime.localeCompare(a.dateTime));
  const shownRecords = ((records.data || []) as MedicalRecord[]).filter(r => match(r.animalId, r.bloodType, r.allergies, r.chronicConditions));
  const query = tab === 'records' ? records : appointments;
  const empty = tab === 'records' ? !shownRecords.length : !shownAppointments.length;

  return <section className="module lost-found-page vetcare-page">
    <header className="module-head">
      <div><span className="eyebrow">PAWRADISE · Health and care</span><h1>VetCare</h1><p>Appointments, medical records and vaccinations for every animal.</p></div>
      <div className="page-header-action">
        {tab === 'appointments' && <><button className="btn secondary" onClick={postRescue}>Post-rescue care</button><button className="btn primary" onClick={book}>Book appointment</button></>}
        {tab === 'records' && <button className="btn primary" onClick={() => editRecord()}>New medical record</button>}
      </div>
    </header>
    <div className="filter-bar">
      <div className="filter-controls">
        <div className="filter-segmented" role="tablist">{tabs.map(([id, label]) => <button key={id} role="tab" aria-selected={tab === id} onClick={() => { setQ(''); setParams({ tab: id }); }}>{label}</button>)}</div>
        {tab !== 'tools' && <label className="filter-search"><input aria-label="Search" placeholder="Search by animal ID, reason or condition" value={q} onChange={e => setQ(e.target.value)}/></label>}
      </div>
    </div>
    {tab === 'tools' ? <div className="report-grid">
      <Card title="Treatment estimate"><p className="card-description">Compare treatment cost with the shelter’s available funds.</p><button className="card-details" onClick={estimate}>Estimate</button></Card>
      <Card title="Adoption clearance"><p className="card-description">Check that an animal is medically ready for adoption.</p><button className="card-details" onClick={clearance}>Check</button></Card>
      <Card title="Vaccine reminders"><p className="card-description">Send reminders for vaccines that are due.</p><button className="card-details" disabled={act.isPending} onClick={reminders}>Send reminders</button></Card>
    </div> : query.isLoading || query.isError || empty ? <div className="vet-state">
      <DataState loading={query.isLoading} error={query.error?.message} empty={empty} onRetry={() => void query.refetch()} emptyTitle={tab === 'records' ? 'No medical records' : 'No appointments'} emptyText="Create one with the button above, or change your search."/>
    </div> : <div className="report-grid">
      {tab === 'appointments' ? shownAppointments.map(a => <Card key={a.id} title={`Animal #${a.animalId}`}>
        <div className="card-meta"><time>{date(a.dateTime)}</time></div>
        <p className="card-description">{a.reason || 'No reason given'}</p>
        <div className="card-footer"><StatusBadge status={a.status}/></div>
        {(a.status === 'SCHEDULED' || a.status === 'CONFIRMED') && <div className="vet-actions">
          <button className="card-details" onClick={() => reschedule(a)}>Reschedule</button>
          <button className="card-details" onClick={() => act.mutate(() => api.setStatus(a.id, 'complete'))}>Complete</button>
          <button className="card-details" onClick={() => setConfirm({ message: 'Cancel this appointment?', run: () => api.setStatus(a.id, 'cancel') })}>Cancel</button>
        </div>}
      </Card>) : shownRecords.map(r => <Card key={r.id} title={`Animal #${r.animalId}`} urgent={!!r.chronicConditions}>
        <div className="card-info-chips">{r.bloodType && <span>Blood {r.bloodType}</span>}{r.allergies && <span>{r.allergies}</span>}</div>
        <p className="card-description">{r.chronicConditions || 'No chronic conditions'}</p>
        <div className="vet-actions">
          <button className="card-details" onClick={() => setVaccinesFor(r.animalId)}>Vaccines</button>
          <button className="card-details" onClick={() => vaccinate(r.animalId)}>Vaccinate</button>
          <button className="card-details" onClick={() => editRecord(r)}>Edit</button>
          <button className="card-details" onClick={() => setConfirm({ message: 'Delete this medical record?', run: () => api.deleteRecord(r.id) })}>Delete</button>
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
