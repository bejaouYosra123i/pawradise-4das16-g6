import { useMemo, useState } from 'react';
import { Route, Routes } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BarChart3, Check, Edit3, FolderTree, PauseCircle, Plus, Search, ShieldCheck, Ticket, Trash2, Truck, Users } from 'lucide-react';
import {
  marketplaceApi,
  type Category,
  type DeliveryStatus,
  type Seller,
  type SellerStatus,
} from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { ConfirmDialog, Field, Modal, Select, Textarea, Toast } from '../../components/ui';
import { deliveryStatuses } from './labels';
import { apiMessage, when } from './logic';
import { DistributionPanel, InteractiveBarChart } from './Charts';
import { Dash, Empty, Guard, KpiCard, MpStatus } from './parts';

const adminNav = [
  { to: '/boutique/admin', label: "Vue d'ensemble", end: true, icon: <BarChart3 size={16} /> },
  { to: '/boutique/admin/vendeurs', label: 'Vendeurs', icon: <Users size={16} /> },
  { to: '/boutique/admin/categories', label: 'Categories', icon: <FolderTree size={16} /> },
  { to: '/boutique/admin/coupons', label: 'Coupons', icon: <Ticket size={16} /> },
  { to: '/boutique/admin/livraisons', label: 'Livraisons', icon: <Truck size={16} /> },
];

export function AdminDashboard() {
  const auth = useAuth();
  const allowed = auth.authenticated && auth.hasRole('ADMIN');

  const sellers = useQuery({
    queryKey: ['mp-admin-sellers'],
    queryFn: marketplaceApi.sellers,
    enabled: allowed,
  });

  const categories = useQuery({
    queryKey: ['mp-categories'],
    queryFn: marketplaceApi.categories,
    enabled: allowed,
  });

  const coupons = useQuery({
    queryKey: ['mp-admin-coupons'],
    queryFn: marketplaceApi.coupons,
    enabled: allowed,
  });

  const products = useQuery({
    queryKey: ['mp-products', '', '', ''],
    queryFn: () => marketplaceApi.products({}),
    enabled: allowed,
  });

  return (
    <Guard
      allowed={allowed}
      title="Administration reservee"
      text={
        auth.authenticated
          ? "Cet espace est reserve aux administrateurs (role ADMIN)."
          : "Connectez-vous avec un compte administrateur pour gerer la Marketplace."
      }
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Connexion
          </button>
        ) : undefined
      }
    >
      <Dash title="PAWRADISE Admin" subtitle="Supervision Marketplace" nav={adminNav}>
        <div className="module-head" style={{ marginBottom: 4 }}>
          <div>
            <span className="eyebrow">PAWRADISE · Administration</span>
            <h1 style={{ margin: '4px 0 0', fontSize: 'clamp(24px, 3vw, 34px)' }}>Gestion Marketplace</h1>
          </div>
          <span className="mp-user-pill">
            <ShieldCheck size={16} color="var(--orange)" />
            ADMIN
          </span>
        </div>

        <Routes>
          <Route
            index
            element={
              <AdminOverview
                sellers={sellers.data ?? []}
                categories={categories.data ?? []}
                coupons={coupons.data ?? []}
                productsCount={products.data?.length ?? 0}
                products={products.data ?? []}
              />
            }
          />
          <Route path="vendeurs" element={<AdminSellers sellers={sellers.data ?? []} loading={sellers.isLoading} error={sellers.error} />} />
          <Route path="categories" element={<AdminCategories categories={categories.data ?? []} loading={categories.isLoading} />} />
          <Route path="coupons" element={<AdminCoupons coupons={coupons.data ?? []} loading={coupons.isLoading} error={coupons.error} />} />
          <Route path="livraisons" element={<AdminDeliveries />} />
        </Routes>
      </Dash>
    </Guard>
  );
}

function AdminOverview({
  sellers,
  categories,
  coupons,
  productsCount,
  products,
}: {
  sellers: Seller[];
  categories: Category[];
  coupons: { used: boolean }[];
  productsCount: number;
  products: { categoryName: string | null }[];
}) {
  const pendingSellers = useMemo(() => sellers.filter((s) => s.status === 'PENDING').length, [sellers]);
  const activeSellers = useMemo(() => sellers.filter((s) => s.status === 'ACTIVE').length, [sellers]);
  const suspendedSellers = useMemo(() => sellers.filter((s) => s.status === 'SUSPENDED').length, [sellers]);
  const activeCoupons = useMemo(() => coupons.filter((c) => !c.used).length, [coupons]);

  const productsByCategory = useMemo(() => {
    const map = new Map<string, number>();
    products.forEach((p) => {
      const key = p.categoryName || 'Autre';
      map.set(key, (map.get(key) ?? 0) + 1);
    });
    return [...map.entries()].map(([label, value]) => ({ label, value }));
  }, [products]);

  return (
    <>
      <div className="mp-kpis">
        <KpiCard label="Boutiques" value={sellers.length} hint={`${pendingSellers} en attente`} icon={<Users size={18} />} />
        <KpiCard label="Categories" value={categories.length} hint="Catalogue actif" icon={<FolderTree size={18} />} />
        <KpiCard label="Coupons" value={coupons.length} hint={`${activeCoupons} disponible(s)`} icon={<Ticket size={18} />} />
        <KpiCard label="Produits" value={productsCount} hint="Total catalogue" icon={<BarChart3 size={18} />} />
      </div>

      <div className="mp-charts-grid">
        <InteractiveBarChart points={productsByCategory} caption="Repartition des produits par categorie" />
        <DistributionPanel
          title="Statut des boutiques"
          items={[
            { label: 'Actives', count: activeSellers, color: '#228753' },
            { label: 'En attente', count: pendingSellers, color: '#ed6200' },
            { label: 'Suspendues', count: suspendedSellers, color: '#bd321e' },
          ]}
        />
      </div>
    </>
  );
}

function AdminSellers({
  sellers,
  loading,
  error,
}: {
  sellers: Seller[];
  loading: boolean;
  error: unknown;
}) {
  const queryClient = useQueryClient();
  const [filter, setFilter] = useState<'ALL' | SellerStatus>('ALL');
  const [confirmAction, setConfirmAction] = useState<{ seller: Seller; action: 'activate' | 'suspend' } | null>(null);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const actionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'activate' | 'suspend' }) =>
      action === 'activate' ? marketplaceApi.activateSeller(id) : marketplaceApi.suspendSeller(id),
    onSuccess: (updated: Seller) => {
      void queryClient.invalidateQueries({ queryKey: ['mp-admin-sellers'] });
      setConfirmAction(null);
      setToast({
        message: `Boutique "${updated.shopName}" ${updated.status === 'ACTIVE' ? 'activee' : 'suspendue'}.`,
        kind: 'success',
      });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const filtered = useMemo(
    () => (filter === 'ALL' ? sellers : sellers.filter((s) => s.status === filter)),
    [sellers, filter],
  );

  if (loading) return <div className="panel loading">Chargement des vendeurs...</div>;
  if (error) {
    return (
      <div className="panel error" role="alert">
        <h2>Erreur</h2>
        <p>{apiMessage(error)}</p>
      </div>
    );
  }

  return (
    <>
      <div className="card-heading" style={{ flexWrap: 'wrap' }}>
        <h2 style={{ margin: 0 }}>Boutiques et vendeurs ({filtered.length})</h2>
        <div className="mp-card-actions">
          {(['ALL', 'PENDING', 'ACTIVE', 'SUSPENDED'] as const).map((status) => (
            <button
              key={status}
              type="button"
              className={`btn mp-btn-sm ${filter === status ? 'primary' : 'secondary'}`}
              onClick={() => setFilter(status)}
            >
              {status === 'ALL' ? 'Tous' : status}
            </button>
          ))}
        </div>
      </div>

      {filtered.length === 0 ? (
        <Empty title="Aucun vendeur" text="Aucune boutique ne correspond a ce filtre." />
      ) : (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Boutique</th>
                <th>Email</th>
                <th>Statut</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((seller) => (
                <tr key={seller.id}>
                  <td>#{seller.id}</td>
                  <td>
                    <strong>{seller.shopName}</strong>
                  </td>
                  <td>{seller.email}</td>
                  <td>
                    <MpStatus value={seller.status} />
                  </td>
                  <td>
                    <div className="mp-table-actions">
                      {seller.status !== 'ACTIVE' && (
                        <button
                          type="button"
                          className="btn primary mp-btn-sm"
                          onClick={() => setConfirmAction({ seller, action: 'activate' })}
                        >
                          <Check size={14} style={{ marginRight: 4 }} />
                          Activer
                        </button>
                      )}
                      {seller.status !== 'SUSPENDED' && (
                        <button
                          type="button"
                          className="btn secondary mp-btn-sm"
                          onClick={() => setConfirmAction({ seller, action: 'suspend' })}
                        >
                          <PauseCircle size={14} style={{ marginRight: 4 }} />
                          Suspendre
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {confirmAction && (
        <ConfirmDialog
          title={confirmAction.action === 'activate' ? 'Activer la boutique' : 'Suspendre la boutique'}
          message={`Confirmer cette action pour "${confirmAction.seller.shopName}" ?`}
          confirmLabel="Confirmer"
          onCancel={() => setConfirmAction(null)}
          onConfirm={() => actionMutation.mutate({ id: confirmAction.seller.id, action: confirmAction.action })}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </>
  );
}

function AdminCategories({ categories, loading }: { categories: Category[]; loading: boolean }) {
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<Category | 'new' | null>(null);
  const [deleting, setDeleting] = useState<Category | null>(null);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const saveMutation = useMutation({
    mutationFn: (payload: { id?: number; body: { name: string; description: string } }) =>
      payload.id
        ? marketplaceApi.updateCategory(payload.id, payload.body)
        : marketplaceApi.createCategory(payload.body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-categories'] });
      setEditing(null);
      setToast({ message: 'Categorie enregistree.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => marketplaceApi.deleteCategory(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-categories'] });
      setDeleting(null);
      setToast({ message: 'Categorie supprimee.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  return (
    <>
      <div className="card-heading">
        <h2 style={{ margin: 0 }}>Categories ({categories.length})</h2>
        <button type="button" className="btn primary mp-btn-sm" onClick={() => setEditing('new')}>
          <Plus size={16} style={{ marginRight: 5 }} />
          Nouvelle categorie
        </button>
      </div>

      {loading && <div className="panel loading">Chargement...</div>}
      {!loading && categories.length === 0 && <Empty title="Aucune categorie" text="Creez une categorie de produits." />}
      {!loading && categories.length > 0 && (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Nom</th>
                <th>Description</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {categories.map((cat) => (
                <tr key={cat.id}>
                  <td>#{cat.id}</td>
                  <td>
                    <strong>{cat.name}</strong>
                  </td>
                  <td>{cat.description || '—'}</td>
                  <td>
                    <div className="mp-table-actions">
                      <button type="button" className="btn secondary mp-btn-sm" onClick={() => setEditing(cat)}>
                        <Edit3 size={14} />
                      </button>
                      <button type="button" className="btn secondary mp-btn-sm" onClick={() => setDeleting(cat)}>
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {editing && (
        <CategoryFormModal
          initial={editing === 'new' ? null : editing}
          saving={saveMutation.isPending}
          onClose={() => setEditing(null)}
          onSubmit={(body) => saveMutation.mutate({ id: editing === 'new' ? undefined : editing.id, body })}
        />
      )}

      {deleting && (
        <ConfirmDialog
          title="Supprimer la categorie"
          message={`Supprimer la categorie "${deleting.name}" ?`}
          confirmLabel="Supprimer"
          onCancel={() => setDeleting(null)}
          onConfirm={() => deleteMutation.mutate(deleting.id)}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </>
  );
}

function CategoryFormModal({
  initial,
  saving,
  onClose,
  onSubmit,
}: {
  initial: Category | null;
  saving: boolean;
  onClose: () => void;
  onSubmit: (body: { name: string; description: string }) => void;
}) {
  const [name, setName] = useState(initial?.name ?? '');
  const [description, setDescription] = useState(initial?.description ?? '');
  const [error, setError] = useState<string | undefined>();

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Nom obligatoire.');
      return;
    }
    setError(undefined);
    onSubmit({ name: name.trim(), description: description.trim() });
  };

  return (
    <Modal title={initial ? `Modifier : ${initial.name}` : 'Nouvelle categorie'} onClose={onClose}>
      <form onSubmit={submit} style={{ display: 'grid', gap: 14 }}>
        <Field label="Nom de la categorie" required error={error}>
          <input value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Textarea label="Description" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
        <div className="dialog-actions" style={{ padding: 0, justifyContent: 'flex-end' }}>
          <button type="button" className="btn secondary" onClick={onClose}>
            Annuler
          </button>
          <button type="submit" className="btn primary" disabled={saving}>
            {saving ? 'Enregistrement...' : 'Enregistrer'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function AdminCoupons({
  coupons,
  loading,
  error,
}: {
  coupons: { id: number; code: string; userId: string; candidatureId: string | null; discountPercent: number; used: boolean; expiresAt: string | null }[];
  loading: boolean;
  error: unknown;
}) {
  const [filter, setFilter] = useState<'ALL' | 'AVAILABLE' | 'USED'>('ALL');
  const filtered = useMemo(() => {
    if (filter === 'AVAILABLE') return coupons.filter((c) => !c.used);
    if (filter === 'USED') return coupons.filter((c) => c.used);
    return coupons;
  }, [coupons, filter]);

  if (loading) return <div className="panel loading">Chargement des coupons...</div>;
  if (error) {
    return (
      <div className="panel error" role="alert">
        <h2>Erreur</h2>
        <p>{apiMessage(error)}</p>
      </div>
    );
  }

  return (
    <>
      <div className="card-heading" style={{ flexWrap: 'wrap' }}>
        <h2 style={{ margin: 0 }}>Coupons generes ({filtered.length})</h2>
        <div className="mp-card-actions">
          {(['ALL', 'AVAILABLE', 'USED'] as const).map((f) => (
            <button
              key={f}
              type="button"
              className={`btn mp-btn-sm ${filter === f ? 'primary' : 'secondary'}`}
              onClick={() => setFilter(f)}
            >
              {f === 'ALL' ? 'Tous' : f === 'AVAILABLE' ? 'Disponibles' : 'Utilises'}
            </button>
          ))}
        </div>
      </div>

      {filtered.length === 0 ? (
        <Empty title="Aucun coupon" text="Aucun coupon enregistre pour ce filtre." />
      ) : (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Remise</th>
                <th>Utilisateur</th>
                <th>Statut</th>
                <th>Expiration</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((coupon) => (
                <tr key={coupon.id}>
                  <td>
                    <strong>{coupon.code}</strong>
                  </td>
                  <td>{coupon.discountPercent}%</td>
                  <td style={{ fontSize: 12 }}>{coupon.userId}</td>
                  <td>
                    <span className={`status-badge ${coupon.used ? 'status-neutral' : 'status-ok'}`}>
                      {coupon.used ? 'Utilise' : 'Disponible'}
                    </span>
                  </td>
                  <td>{when(coupon.expiresAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}

function AdminDeliveries() {
  const queryClient = useQueryClient();
  const [orderIdInput, setOrderIdInput] = useState('');
  const [orderId, setOrderId] = useState<number | null>(null);
  const [status, setStatus] = useState<DeliveryStatus>('PREPARING');
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const delivery = useQuery({
    queryKey: ['mp-admin-delivery', orderId],
    queryFn: async () => {
      const data = await marketplaceApi.deliveryByOrder(orderId!);
      setStatus(data.status);
      return data;
    },
    enabled: orderId !== null && orderId > 0,
  });

  const updateMutation = useMutation({
    mutationFn: () => marketplaceApi.updateDelivery(orderId!, status),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-admin-delivery', orderId] });
      setToast({ message: `Statut de livraison mis a jour.`, kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const search = (e: React.FormEvent) => {
    e.preventDefault();
    const id = Number(orderIdInput.trim());
    if (!Number.isInteger(id) || id <= 0) return;
    setOrderId(id);
  };

  return (
    <>
      <form className="mp-filters" style={{ gridTemplateColumns: '2fr auto' }} onSubmit={search}>
        <label>
          Rechercher une livraison par ID de commande
          <input
            type="number"
            min="1"
            value={orderIdInput}
            onChange={(e) => setOrderIdInput(e.target.value)}
            placeholder="Ex: 1"
          />
        </label>
        <button type="submit" className="btn primary">
          <Search size={16} style={{ marginRight: 6 }} />
          Charger
        </button>
      </form>

      {delivery.isLoading && <div className="panel loading">Chargement de la livraison...</div>}
      {delivery.isError && (
        <div className="panel error" role="alert">
          <h2>Livraison introuvable</h2>
          <p>{apiMessage(delivery.error)}</p>
        </div>
      )}

      {delivery.isSuccess && delivery.data && (
        <section className="panel" style={{ margin: 0 }}>
          <div className="card-heading" style={{ flexWrap: 'wrap' }}>
            <div>
              <h2 style={{ margin: '0 0 4px' }}>Commande #{delivery.data.orderId}</h2>
              <p className="muted" style={{ margin: 0 }}>
                Suivi : {delivery.data.trackingNumber} · Adresse : {delivery.data.address}
              </p>
            </div>
            <div className="mp-card-actions">
              <MpStatus value={delivery.data.priority} />
              <MpStatus value={delivery.data.status} />
            </div>
          </div>

          <div style={{ display: 'flex', gap: 12, alignItems: 'end', flexWrap: 'wrap', marginTop: 18 }}>
            <Select label="Nouveau statut" value={status} onChange={(e) => setStatus(e.target.value as DeliveryStatus)}>
              {deliveryStatuses.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.label}
                </option>
              ))}
            </Select>
            <button
              type="button"
              className="btn primary"
              disabled={updateMutation.isPending}
              onClick={() => updateMutation.mutate()}
            >
              {updateMutation.isPending ? 'Mise a jour...' : 'Mettre a jour'}
            </button>
          </div>
        </section>
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </>
  );
}
