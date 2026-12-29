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
import { useAuth } from '../../auth/AuthProvider';
import { getUsername } from '../../auth/keycloak';
import './adoption.css';

const listingSchema = z.object({
 idAnimal: z.string().trim().min(1, 'Animal requis'),
 idRefuge: z.string().trim().min(1, 'Refuge requis'),
 description: z.string().max(2000, 'Description trop longue'),
 disponible: z.boolean(),
});

const candidateSchema = z.object({
 idCandidat: z.string().trim().min(1, 'Candidat requis'),
 message: z.string().max(2000, 'Message trop long'),
});

type ListingForm = Omit<AnnonceInput, 'description'> & { description: string };

const statusLabels: Record<StatutCandidature, string> = {
 EN_ATTENTE: 'En attente',
 EN_EXAMEN: 'En examen',
 APPROUVEE: 'Approuvée',
 REFUSEE: 'Refusée',
 ANNULEE: 'Annulée',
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
 const { hasRole, authenticated, name } = useAuth();
 const isAdmin = hasRole('ADMIN');

 const [filter, setFilter] = useState<'all' | 'yes' | 'no'>(isAdmin ? 'all' : 'yes');
 const [search, setSearch] = useState('');
 const [page, setPage] = useState(1);
 const [formOpen, setFormOpen] = useState(false);
 const [editing, setEditing] = useState<Annonce | null>(null);
 const [detailId, setDetailId] = useState<number | null>(() => {
  const id = Number(params.get('listing'));
  return id > 0 ? id : null;
 });
 const [candidateFor, setCandidateFor] = useState<number | null>(null);
 const [confirm, setConfirm] = useState<{ id: number; type: 'listing' | 'candidate' } | null>(null);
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
     .toLocaleLowerCase('fr-FR')
     .includes(search.toLocaleLowerCase('fr-FR'))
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
  defaultValues: { idCandidat: getUsername(), message: '' },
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
   setToast(editing ? 'Annonce mise à jour' : 'Annonce créée');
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
   setToast('Action effectuée');
  },
  onError: (e: Error) => setToast(e.message),
 });

 const candidateMutation = useMutation({
  mutationFn: (v: { id: number; data: { idCandidat: string; message: string } }) =>
   adoptionApi.createCandidate(v.id, v.data),
  onSuccess: () => {
   refresh();
   setCandidateFor(null);
   candidateForm.reset({ idCandidat: getUsername(), message: '' });
   setToast('Candidature envoyée');
  },
  onError: (e: Error) => setToast(e.message),
 });

 const statusMutation = useMutation({
  mutationFn: (v: { id: number; status: StatutCandidature }) =>
   adoptionApi.changeCandidateStatus(v.id, v.status),
  onSuccess: () => {
   refresh();
   setToast('Statut mis à jour');
  },
  onError: (e: Error) => setToast(e.message),
 });

 const deleteCandidate = useMutation({
  mutationFn: (id: number) => adoptionApi.removeCandidate(id),
  onSuccess: () => {
   refresh();
   setConfirm(null);
   setToast('Candidature supprimée');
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

 const openCreate = () => {
  setEditing(null);
  setFormOpen(true);
  listingForm.reset({ idAnimal: '', idRefuge: '', description: '', disponible: true });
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
  <section className={`module adoption-page ${isAdmin ? 'admin' : 'user'}`}>
   {/* Bandeau rôle */}
   <div className={`role-banner ${isAdmin ? 'admin' : 'user'}`}>
    <div className="role-banner-left">
     <span className="role-icon">{isAdmin ? '🛡️' : '👤'}</span>
     <div>
      <strong>{isAdmin ? "Console d'administration" : 'Espace utilisateur'}</strong>
      <div className="role-sub">
       Connecté en tant que <strong>{name || 'invité'}</strong>
      </div>
     </div>
    </div>
    <span className="role-badge">{isAdmin ? 'ADMIN' : (authenticated ? 'USER' : 'GUEST')}</span>
   </div>

   {/* Header */}
   <header className="adoption-header">
    <div>
     <h1>{isAdmin ? 'Administration — Annonces' : 'Adoption'}</h1>
     <p>
      {isAdmin
       ? 'Créez, modifiez, fermez ou supprimez les annonces.'
       : 'Parcourez les annonces et postulez.'}
     </p>
    </div>
    <div className="adoption-actions">
     {isAdmin ? (
      <>
       <button className="btn secondary-pill" onClick={() => { setFilter('all'); setPage(1); }}>
        Toutes
       </button>
       <button className="btn primary" onClick={openCreate}>
        + Nouvelle annonce
       </button>
      </>
     ) : (
      <button className="btn secondary-pill" onClick={() => { setFilter('yes'); setPage(1); }}>
       Voir les annonces disponibles
      </button>
     )}
    </div>
   </header>

   {/* Filtres */}
   <div className="adoption-filter-card">
    <div className="adoption-tabs">
     <button className={filter === 'all' ? 'active' : ''} onClick={() => { setFilter('all'); setPage(1); }}>
      Toutes <span className="count">{rows.length}</span>
     </button>
     <button className={filter === 'yes' ? 'active' : ''} onClick={() => { setFilter('yes'); setPage(1); }}>
      Disponibles
     </button>
     <button className={filter === 'no' ? 'active' : ''} onClick={() => { setFilter('no'); setPage(1); }}>
      Fermées
     </button>
    </div>

    <div className="adoption-search-row">
     <div className="search-box">
      <span aria-hidden="true">🔍</span>
      <input
       value={search}
       onChange={(e) => { setSearch(e.target.value); setPage(1); }}
       placeholder="Rechercher par animal, refuge ou description…"
      />
     </div>
     <span className="muted">Affichage {shown.length} sur {filtered.length}</span>
    </div>
   </div>

   <DataState
    loading={list.isLoading}
    error={list.error instanceof Error ? list.error.message : undefined}
    empty={!list.isLoading && !list.isError && !filtered.length}
    onRetry={() => void list.refetch()}
    emptyTitle="Aucune annonce"
    emptyText="Créez une annonce ou modifiez les filtres."
   />

   {/* Grille */}
   {!list.isLoading && !list.isError && (
    <div className="adoption-grid">
     {shown.map((a) => (
      <article className="adoption-card v2" key={a.id}>
       <div className="card-banner">
        <span className={`banner-badge ${a.disponible ? 'open' : 'closed'}`}>
         {a.disponible ? 'DISPONIBLE' : 'FERMÉE'}
        </span>
        <span className="banner-emoji" aria-hidden="true">
         {/cat|chat/i.test((a.description || '') + (a.idAnimal || '')) ? '🐱' : '🐶'}
        </span>
       </div>

       <div className="card-body">
        <div className="card-title-row">
         <h2>{a.idAnimal}</h2>
         <span className="muted">#{a.id}</span>
        </div>

        <div className="card-meta">
         <span>📍 Refuge : {a.idRefuge}</span>
         <span>
          {a.dateAnnonce
           ? new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', year: 'numeric' }).format(new Date(a.dateAnnonce))
           : '—'}
         </span>
        </div>

        <div className="card-tags">
         <span className="tag blue">Adoption</span>
         <span className="tag amber">
          {a.idRefuge === 'LOST-FOUND' || a.idAnimal?.startsWith('LF-') ? 'Lost & Found' : 'Refuge'}
         </span>
        </div>

        <p className="card-desc">{a.description || 'Aucune description'}</p>

        <div className="card-footer">
         <span className={`status-chip ${a.disponible ? 'open' : 'closed'}`}>
          {a.disponible ? 'Ouverte' : 'Fermée'}
         </span>
         <button className="btn outline-pill" onClick={() => setDetailId(a.id)}>
          Voir détails →
         </button>
        </div>

        {isAdmin ? (
         <details className="manage">
          <summary>Gérer</summary>
          <div className="card-actions">
           <button onClick={() => beginEdit(a)}>Modifier</button>
           <button onClick={() => listingAction.mutate({ id: a.id, action: a.disponible ? 'close' : 'publish' })}>
            {a.disponible ? 'Fermer' : 'Publier'}
           </button>
           <button onClick={() => setConfirm({ id: a.id, type: 'listing' })}>Supprimer</button>
          </div>
         </details>
        ) : (
         <button
          className="btn primary apply-btn"
          disabled={!a.disponible}
          onClick={() => setCandidateFor(a.id)}
         >
          Postuler
         </button>
        )}
       </div>
      </article>
     ))}
    </div>
   )}

   <Pagination page={page} pages={pages} onChange={setPage} />

   {/* Modale listing */}
   {formOpen && (
    <Modal
     title={editing ? "Modifier l'annonce" : 'Nouvelle annonce'}
     onClose={() => { setEditing(null); setFormOpen(false); listingForm.reset(); }}
    >
     <p className="modal-hint">Les champs marqués sont obligatoires.</p>
     <form className="listing-form" onSubmit={listingForm.handleSubmit((d) => listingMutation.mutate(d))}>
      <div className="form-grid">
       <Field label="Animal" error={listingForm.formState.errors.idAnimal?.message}>
        <input {...listingForm.register('idAnimal')} placeholder="Ex. Chiot-001, LF-12…" />
       </Field>
       <Field label="Refuge" error={listingForm.formState.errors.idRefuge?.message}>
        <input {...listingForm.register('idRefuge')} placeholder="Ex. R1, LOST-FOUND…" />
       </Field>
      </div>

      <Field label="Description" error={listingForm.formState.errors.description?.message}>
       <textarea rows={4} maxLength={2000} placeholder="Décris l’animal, son état, son caractère…" {...listingForm.register('description')} />
      </Field>

      <label className="check-field">
       <input type="checkbox" {...listingForm.register('disponible')} />
       <span>Annonce disponible</span>
      </label>

      <div className="modal-actions">
       <button
        type="button"
        className="btn outline-pill"
        onClick={() => { setEditing(null); setFormOpen(false); listingForm.reset(); }}
       >
        Annuler
       </button>
       <button className="btn primary" disabled={listingMutation.isPending}>
        {listingMutation.isPending ? 'Enregistrement…' : 'Enregistrer'}
       </button>
      </div>
     </form>
    </Modal>
   )}

   {/* Modale candidature */}
   {candidateFor !== null && (
    <Modal title="Postuler à cette annonce" onClose={() => setCandidateFor(null)}>
     <form onSubmit={candidateForm.handleSubmit((d) => candidateMutation.mutate({ id: candidateFor, data: d }))}>
      <Field label="Candidat" error={candidateForm.formState.errors.idCandidat?.message}>
       <input {...candidateForm.register('idCandidat')} placeholder="Votre identifiant" />
      </Field>
      <Field label="Message" error={candidateForm.formState.errors.message?.message}>
       <textarea rows={4} placeholder="Expliquez votre motivation…" {...candidateForm.register('message')} />
      </Field>
      <div className="modal-actions">
       <button type="button" className="btn outline-pill" onClick={() => setCandidateFor(null)}>Annuler</button>
       <button className="btn primary" disabled={candidateMutation.isPending}>
        {candidateMutation.isPending ? 'Envoi…' : 'Envoyer'}
       </button>
      </div>
     </form>
    </Modal>
   )}

   {/* Modale détails */}
   {detailId !== null && (
    <Modal title="Détails de l'annonce" wide onClose={() => setDetailId(null)}>
     {detail.isLoading ? (
      <p>Chargement…</p>
     ) : detail.isError ? (
      <DataState loading={false} error={(detail.error as Error).message} empty={false} onRetry={() => void detail.refetch()} />
     ) : (
      detail.data && (
       <>
        <span className="eyebrow">#{detail.data.id}</span>
        <h2>{detail.data.idAnimal}</h2>
        <p>Refuge : {detail.data.idRefuge}</p>
        <p>{detail.data.description || 'Aucune description'}</p>
        <StatusBadge available={detail.data.disponible} />
        <p>
         Date :{' '}
         {detail.data.dateAnnonce
          ? new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' }).format(new Date(detail.data.dateAnnonce))
          : '—'}{' '}
         · {detail.data.nombreCandidatures} candidature(s)
        </p>
        <p>Origine : {detail.data.origine}</p>
        <p><strong>Mission de sauvetage :</strong> {detail.data.statutMission}</p>
        <h3>Clearance Vétérinaire</h3>
        {clearance.isLoading ? (
         <p>Chargement…</p>
        ) : clearance.isError ? (
         <p className="muted">Clearance indisponible</p>
        ) : (
         <div className="clearance-card">{renderFields(clearance.data)}</div>
        )}
        <h3>Candidatures</h3>
        {candidates.isLoading ? (
         <p>Chargement…</p>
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
         <p>Aucune candidature</p>
        )}
       </>
      )
     )}
    </Modal>
   )}

   {confirm && (
    <ConfirmDialog
     message={confirm.type === 'listing' ? "Supprimer cette annonce ?" : 'Supprimer cette candidature ?'}
     onCancel={() => setConfirm(null)}
     onConfirm={() =>
      confirm.type === 'listing'
       ? listingAction.mutate({ id: confirm.id, action: 'delete' })
       : deleteCandidate.mutate(confirm.id)
     }
     confirmLabel="Supprimer"
    />
   )}
   {toast && <Toast message={toast} onClose={() => setToast('')} />}
  </section>
 );
}

function CandidateRow({ c, onStatus, onDelete }: { c: Candidature; onStatus: (s: StatutCandidature) => void; onDelete: () => void }) {
 const allowed = transitions[c.statut];
 return (
  <article className="candidate-row">
   <div>
    <strong>{c.idCandidat}</strong>
    <span>{c.message || 'Aucun message'}</span>
    <StatusBadge status={c.statut} label={statusLabels[c.statut]} />
   </div>
   <div className="candidate-actions">
    <select
     aria-label={`Statut ${c.id}`}
     value=""
     disabled={!allowed.length}
     onChange={(e) => e.target.value && onStatus(e.target.value as StatutCandidature)}
    >
     <option value="">Statut</option>
     {allowed.map((s) => (
      <option key={s} value={s}>{statusLabels[s]}</option>
     ))}
    </select>
    <button onClick={onDelete}>Supprimer</button>
   </div>
  </article>
 );
}

function renderFields(value: unknown): ReactNode {
 if (value === null || value === undefined) return '—';
 if (typeof value === 'boolean') return value ? 'Oui' : 'Non';
 if (typeof value === 'object') {
  if (Array.isArray(value))
   return value.length ? (
    <ul>{value.map((item, i) => <li key={i}>{renderFields(item)}</li>)}</ul>
   ) : 'Aucun';
  return (
   <dl className="clearance-grid">
    {Object.entries(value as Record<string, unknown>).map(([key, item]) => (
     <div key={key}>
      <dt>{key.replace(/([A-Z])/g, ' $1').replaceAll('_', ' ').replace(/^./, (c) => c.toLocaleUpperCase('fr-FR'))}</dt>
      <dd>{renderFields(item)}</dd>
     </div>
    ))}
   </dl>
  );
 }
 return String(value);
}
