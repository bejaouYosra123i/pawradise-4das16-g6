import { type ReactNode, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
 adoptionApi,
 type Annonce,
 type AnnonceInput,
 type Candidature,
 type StatutCandidature,
} from '../../api/adoption';
import {
 ConfirmDialog,
 DataState,
 Field,
 Modal,
 Pagination,
 StatusBadge,
 Toast,
} from '../../components/ui';
import { en } from '../../i18n/en';
import './adoption.css';

const listingSchema = z.object({
 idAnimal: z.string().trim().min(1, en.adoption.animalRequired),
 idRefuge: z.string().trim().min(1, en.adoption.shelterRequired),
 description: z.string().max(2000, en.adoption.descriptionLimit),
 disponible: z.boolean(),
});

const candidateSchema = z.object({
 idCandidat: z.string().trim().min(1, en.adoption.candidateRequired),
 message: z.string().max(2000, en.adoption.messageLimit),
});

type ListingForm = Omit<AnnonceInput, 'description'> & { description: string };

const statusLabels: Record<StatutCandidature, string> = {
 EN_ATTENTE: 'Pending',
 EN_EXAMEN: 'In review',
 APPROUVEE: 'Approved',
 REFUSEE: 'Rejected',
 ANNULEE: 'Cancelled',
};

const transitions: Record<StatutCandidature, StatutCandidature[]> = {
 EN_ATTENTE: ['EN_EXAMEN', 'ANNULEE'],
 EN_EXAMEN: ['APPROUVEE', 'REFUSEE', 'ANNULEE'],
 APPROUVEE: [],
 REFUSEE: [],
 ANNULEE: [],
};

export default function AdoptionPage() {
 const [params] = useSearchParams();
 const qc = useQueryClient();

 const [filter, setFilter] = useState<'all' | 'yes' | 'no'>('yes');
 const [search, setSearch] = useState('');
 const [page, setPage] = useState(1);
 const [formOpen, setFormOpen] = useState(false);
 const [editing, setEditing] = useState<Annonce | null>(null);
 const [detailId, setDetailId] = useState<number | null>(() => {
  const id = Number(params.get('listing'));
  return id > 0 ? id : null;
 });
 const [candidateFor, setCandidateFor] = useState<number | null>(null);
 const [confirm, setConfirm] = useState<{ id: number; type: 'listing' | 'candidate' } | null>(
     null
 );
 const [toast, setToast] = useState('');

 const list = useQuery({
  queryKey: ['adoption', 'annonces', filter],
  queryFn: () => adoptionApi.list(filter === 'all' ? undefined : filter === 'yes'),
 });

 const rows = useMemo<Annonce[]>(() => list.data ?? [], [list.data]);

 const filtered = useMemo(
     () =>
         rows.filter((a: Annonce) =>
             `${a.idAnimal} ${a.idRefuge} ${a.description || ''}`
                 .toLocaleLowerCase('en-GB')
                 .includes(search.toLocaleLowerCase('en-GB'))
         ),
     [rows, search]
 );

 const pages = Math.max(1, Math.ceil(filtered.length / 8));
 const shown = filtered.slice((page - 1) * 8, page * 8);

 const listingForm = useForm<ListingForm>({
  resolver: zodResolver(listingSchema),
  defaultValues: { idAnimal: '', idRefuge: '', description: '', disponible: true },
 });

 const candidateForm = useForm<{ idCandidat: string; message: string }>({
  resolver: zodResolver(candidateSchema),
  defaultValues: { idCandidat: localStorage.getItem('pawradise-userId') || '', message: '' },
 });

 const refresh = () => void qc.invalidateQueries({ queryKey: ['adoption'] });

 const listingMutation = useMutation({
  mutationFn: (d: ListingForm) => {
   const v: AnnonceInput = { ...d, description: d.description || null };
   return editing ? adoptionApi.update(editing.id, v) : adoptionApi.create(v);
  },
  onSuccess: () => {
   refresh();
   setFormOpen(false);
   setEditing(null);
   listingForm.reset();
   setToast(editing ? en.adoption.listingUpdated : en.adoption.listingCreated);
  },
  onError: (e: Error) => setToast(e.message),
 });

 const listingAction = useMutation({
  mutationFn: (v: { id: number; action: 'publish' | 'close' | 'delete' }) =>
      v.action === 'publish'
          ? adoptionApi.publish(v.id)
          : v.action === 'close'
              ? adoptionApi.close(v.id)
              : adoptionApi.remove(v.id),
  onSuccess: () => {
   refresh();
   setConfirm(null);
   setToast(en.adoption.listingAction);
  },
  onError: (e: Error) => setToast(e.message),
 });

 const candidateMutation = useMutation({
  mutationFn: (v: { id: number; data: { idCandidat: string; message: string } }) =>
      adoptionApi.createCandidate(v.id, v.data),
  onSuccess: () => {
   refresh();
   setCandidateFor(null);
   candidateForm.reset({
    idCandidat: localStorage.getItem('pawradise-userId') || '',
    message: '',
   });
   setToast(en.adoption.candidateSent);
  },
  onError: (e: Error) => setToast(e.message),
 });

 const statusMutation = useMutation({
  mutationFn: (v: { id: number; status: StatutCandidature }) =>
      adoptionApi.changeCandidateStatus(v.id, v.status),
  onSuccess: () => {
   refresh();
   setToast(en.adoption.candidateStatus);
  },
  onError: (e: Error) => setToast(e.message),
 });

 const deleteCandidate = useMutation({
  mutationFn: (id: number) => adoptionApi.removeCandidate(id),
  onSuccess: () => {
   refresh();
   setConfirm(null);
   setToast(en.adoption.candidateRemoved);
  },
  onError: (e: Error) => setToast(e.message),
 });

 const beginEdit = (a: Annonce) => {
  setEditing(a);
  setFormOpen(true);
  listingForm.reset({
   idAnimal: a.idAnimal,
   idRefuge: a.idRefuge,
   description: a.description || '',
   disponible: a.disponible,
  });
 };

 const detail = useQuery({
  queryKey: ['adoption', 'detail', detailId],
  queryFn: () => adoptionApi.details(detailId!),
  enabled: detailId !== null,
 });

 const candidates = useQuery({
  queryKey: ['adoption', 'candidatures', detailId],
  queryFn: () => adoptionApi.candidates(detailId!),
  enabled: detailId !== null,
 });

 const clearance = useQuery({
  queryKey: ['vetcare', 'clearance', detailId],
  queryFn: () => adoptionApi.clearance(detailId!),
  enabled: detailId !== null,
  retry: false,
 });

 return (
     <section className="module adoption-page">
      {/* ---------- Header ---------- */}
      <header className="adoption-header">
       <div>
        <h1>{en.adoption.title}</h1>
        <p>{en.adoption.description}</p>
       </div>
       <div className="adoption-actions">
        <button
            className="btn secondary-pill"
            onClick={() => {
             setFilter('yes');
             setPage(1);
            }}
        >
         Browse available
        </button>
        <button
            className="btn primary"
            onClick={() => {
             setEditing(null);
             setFormOpen(true);
             listingForm.reset({ idAnimal: '', idRefuge: '', description: '', disponible: true });
            }}
        >
         + {en.adoption.create}
        </button>
       </div>
      </header>

      {/* ---------- Filtres ---------- */}
      <div className="adoption-filter-card">
       <div className="adoption-tabs">
        <button
            className={filter === 'all' ? 'active' : ''}
            onClick={() => {
             setFilter('all');
             setPage(1);
            }}
        >
         All <span className="count">{rows.length}</span>
        </button>
        <button
            className={filter === 'yes' ? 'active' : ''}
            onClick={() => {
             setFilter('yes');
             setPage(1);
            }}
        >
         Available
        </button>
        <button
            className={filter === 'no' ? 'active' : ''}
            onClick={() => {
             setFilter('no');
             setPage(1);
            }}
        >
         Closed
        </button>
       </div>

       <div className="adoption-search-row">
        <div className="search-box">
         <span aria-hidden="true">{'\u{1F50D}'}</span>
         <input
             value={search}
             onChange={(e) => {
              setSearch(e.target.value);
              setPage(1);
             }}
             placeholder="Search by animal, shelter or description..."
         />
        </div>
        <span className="muted">
            Showing {shown.length} of {filtered.length}
          </span>
       </div>
      </div>

      {/* ---------- Data state ---------- */}
      <DataState
          loading={list.isLoading}
          error={list.error instanceof Error ? list.error.message : undefined}
          empty={!list.isLoading && !list.isError && !filtered.length}
          onRetry={() => void list.refetch()}
          emptyTitle={en.common.emptyTitle}
          emptyText={en.common.emptyText}
      />

      {/* ---------- Grille cartes ---------- */}
      {!list.isLoading && !list.isError && (
          <div className="adoption-grid">
           {shown.map((a) => (
               <article className="adoption-card v2" key={a.id}>
                <div className="card-banner">
                <span className={`banner-badge ${a.disponible ? 'open' : 'closed'}`}>
                  {a.disponible ? 'AVAILABLE' : 'CLOSED'}
                </span>
                 <span className="banner-emoji" aria-hidden="true">{/cat|chat/i.test((a.description || '') + (a.idAnimal || '')) ? '\u{1F431}' : '\u{1F436}'}</span>
                </div>

                <div className="card-body">
                 <div className="card-title-row">
                  <h2>{a.idAnimal}</h2>
                  <span className="muted">#{a.id}</span>
                 </div>

                 <div className="card-meta">
                  <span>{'\u{1F4CD}'} Shelter: {a.idRefuge}</span>
                  <span>
                    {a.dateAnnonce
                        ? new Intl.DateTimeFormat('en-GB', {
                         day: 'numeric',
                         month: 'short',
                         year: 'numeric',
                        }).format(new Date(a.dateAnnonce))
                        : 'â€”'}
                  </span>
                 </div>

                 <div className="card-tags">
                  <span className="tag blue">Adoption</span>
                  <span className="tag amber">
                    {a.idRefuge === 'LOST-FOUND' || a.idAnimal?.startsWith('LF-')
                        ? 'Lost & Found'
                        : 'Refuge'}
                  </span>
                 </div>

                 <p className="card-desc">{a.description || en.adoption.noDescription}</p>

                 <div className="card-footer">
                  <span className={`status-chip ${a.disponible ? 'open' : 'closed'}`}>
                    {a.disponible ? 'Open' : 'Closed'}
                  </span>
                  <button className="btn outline-pill" onClick={() => setDetailId(a.id)}>
                   View details {'\u2192'}
                  </button>
                 </div>

                 <details className="manage">
                  <summary>{en.adoption.manage}</summary>
                  <div className="card-actions">
                   <button onClick={() => beginEdit(a)}>{en.adoption.edit}</button>
                   <button
                       onClick={() =>
                           listingAction.mutate({
                            id: a.id,
                            action: a.disponible ? 'close' : 'publish',
                           })
                       }
                   >
                    {a.disponible ? en.adoption.close : en.adoption.publish}
                   </button>
                   <button onClick={() => setConfirm({ id: a.id, type: 'listing' })}>
                    {en.adoption.delete}
                   </button>
                   <button onClick={() => setCandidateFor(a.id)} disabled={!a.disponible}>
                    {en.adoption.apply}
                   </button>
                  </div>
                 </details>
                </div>
               </article>
           ))}
          </div>
      )}

      <Pagination page={page} pages={pages} onChange={setPage} />

      {/* ---------- Modale listing ---------- */}
      {formOpen && (
          <Modal
              title={editing ? en.adoption.editTitle : en.adoption.createTitle}
              onClose={() => {
               setEditing(null);
               setFormOpen(false);
               listingForm.reset();
              }}
          >
           <p>{en.adoption.requiredHint}</p>
           <form onSubmit={listingForm.handleSubmit((d) => listingMutation.mutate(d))}>
            <Field
                label={en.adoption.animalId}
                error={listingForm.formState.errors.idAnimal?.message}
            >
             <input {...listingForm.register('idAnimal')} />
            </Field>
            <Field
                label={en.adoption.shelterId}
                error={listingForm.formState.errors.idRefuge?.message}
            >
             <input {...listingForm.register('idRefuge')} />
            </Field>
            <Field
                label={en.adoption.description}
                error={listingForm.formState.errors.description?.message}
            >
             <textarea rows={4} maxLength={2000} {...listingForm.register('description')} />
            </Field>
            <label className="check-field">
             <input type="checkbox" {...listingForm.register('disponible')} />
             {en.adoption.isAvailable}
            </label>
            <button className="btn primary" disabled={listingMutation.isPending}>
             {listingMutation.isPending ? en.adoption.saving : en.adoption.save}
            </button>
           </form>
          </Modal>
      )}

      {/* ---------- Modale candidature ---------- */}
      {candidateFor !== null && (
          <Modal title={en.adoption.candidateTitle} onClose={() => setCandidateFor(null)}>
           <form
               onSubmit={candidateForm.handleSubmit((d) =>
                   candidateMutation.mutate({ id: candidateFor, data: d })
               )}
           >
            <Field
                label={en.adoption.candidateId}
                error={candidateForm.formState.errors.idCandidat?.message}
            >
             <input {...candidateForm.register('idCandidat')} />
            </Field>
            <Field
                label={en.adoption.message}
                error={candidateForm.formState.errors.message?.message}
            >
             <textarea rows={4} {...candidateForm.register('message')} />
            </Field>
            <button className="btn primary" disabled={candidateMutation.isPending}>
             {en.adoption.send}
            </button>
           </form>
          </Modal>
      )}

      {/* ---------- Modale dÃ©tails ---------- */}
      {detailId !== null && (
          <Modal title={en.adoption.detail} wide onClose={() => setDetailId(null)}>
           {detail.isLoading ? (
               <p>{en.adoption.loadingDetail}</p>
           ) : detail.isError ? (
               <DataState
                   loading={false}
                   error={(detail.error as Error).message}
                   empty={false}
                   onRetry={() => void detail.refetch()}
               />
           ) : (
               detail.data && (
                   <>
                    <span className="eyebrow">#{detail.data.id}</span>
                    <h2>{detail.data.idAnimal}</h2>
                    <p>
                     {en.adoption.shelter}: {detail.data.idRefuge}
                    </p>
                    <p>{detail.data.description || en.adoption.noDescription}</p>
                    <StatusBadge available={detail.data.disponible} />
                    <p>
                     {en.adoption.date}:{' '}
                     {detail.data.dateAnnonce
                         ? new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium' }).format(
                             new Date(detail.data.dateAnnonce)
                         )
                         : en.adoption.noneValue}{' '}
                     Â· {detail.data.nombreCandidatures} {en.adoption.candidates.toLowerCase()}
                    </p>
                    <p>
                     {en.adoption.origin}: {detail.data.origine}
                    </p>
                    <p>
                     <strong>Mission de sauvetage:</strong> {detail.data.statutMission}
                    </p>
                    <h3>{en.adoption.clearance}</h3>
                    {clearance.isLoading ? (
                        <p>{en.adoption.loading}</p>
                    ) : clearance.isError ? (
                        <p className="muted">{en.adoption.clearanceUnavailable}</p>
                    ) : (
                        <div className="clearance-card">{renderFields(clearance.data)}</div>
                    )}
                    <h3>{en.adoption.candidates}</h3>
                    {candidates.isLoading ? (
                        <p>{en.adoption.loading}</p>
                    ) : candidates.isError ? (
                        <p role="alert">{(candidates.error as Error).message}</p>
                    ) : candidates.data?.length ? (
                        <div className="candidate-list">
                         {candidates.data.map((c: Candidature) => (
                             <CandidateRow
                                 key={c.id}
                                 c={c}
                                 onStatus={(status) => statusMutation.mutate({ id: c.id, status })}
                                 onDelete={() => setConfirm({ id: c.id, type: 'candidate' })}
                             />
                         ))}
                        </div>
                    ) : (
                        <p>{en.adoption.none}</p>
                    )}
                   </>
               )
           )}
          </Modal>
      )}

      {/* ---------- Confirm & Toast ---------- */}
      {confirm && (
          <ConfirmDialog
              message={
               confirm.type === 'listing' ? en.adoption.listingDelete : en.adoption.candidateDelete
              }
              onCancel={() => setConfirm(null)}
              onConfirm={() =>
                  confirm.type === 'listing'
                      ? listingAction.mutate({ id: confirm.id, action: 'delete' })
                      : deleteCandidate.mutate(confirm.id)
              }
              confirmLabel={en.adoption.delete}
          />
      )}
      {toast && <Toast message={toast} onClose={() => setToast('')} />}
     </section>
 );
}

function CandidateRow({
                       c,
                       onStatus,
                       onDelete,
                      }: {
 c: Candidature;
 onStatus: (s: StatutCandidature) => void;
 onDelete: () => void;
}) {
 const allowed = transitions[c.statut];
 return (
     <article className="candidate-row">
      <div>
       <strong>{c.idCandidat}</strong>
       <span>{c.message || en.adoption.candidateNone}</span>
       <StatusBadge status={c.statut} label={statusLabels[c.statut]} />
      </div>
      <div className="candidate-actions">
       <select
           aria-label={`${en.adoption.status} ${c.id}`}
           value=""
           disabled={!allowed.length}
           onChange={(e) => e.target.value && onStatus(e.target.value as StatutCandidature)}
       >
        <option value="">{en.adoption.status}</option>
        {allowed.map((s) => (
            <option key={s} value={s}>
             {statusLabels[s]}
            </option>
        ))}
       </select>
       <button onClick={onDelete}>{en.adoption.delete}</button>
      </div>
     </article>
 );
}

function renderFields(value: unknown): ReactNode {
 if (value === null || value === undefined) return en.adoption.noneValue;
 if (typeof value === 'boolean') return value ? en.adoption.yes : en.adoption.no;
 if (typeof value === 'object') {
  if (Array.isArray(value))
   return value.length ? (
       <ul>
        {value.map((item, i) => (
            <li key={i}>{renderFields(item)}</li>
        ))}
       </ul>
   ) : (
       en.adoption.emptyArray
   );
  return (
      <dl className="clearance-grid">
       {Object.entries(value as Record<string, unknown>).map(([key, item]) => (
           <div key={key}>
            <dt>
             {key
                 .replace(/([A-Z])/g, ' $1')
                 .replaceAll('_', ' ')
                 .replace(/^./, (c) => c.toLocaleUpperCase('en-GB'))}
            </dt>
            <dd>{renderFields(item)}</dd>
           </div>
       ))}
      </dl>
  );
 }
 return String(value);
}
