import { useMemo, useState } from 'react';
import { Link, Route, Routes } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, BarChart3, Edit3, Package, Plus, ShoppingBag, Store, Trash2 } from 'lucide-react';
import { ApiError } from '../../api/http';
import {
  marketplaceApi,
  type Product,
  type ProductInput,
  type Seller,
  type TargetAnimal,
} from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { ConfirmDialog, Field, Modal, Select, Textarea, Toast } from '../../components/ui';
import { animals } from './labels';
import { apiMessage, money, salesByDay, sumAmounts, when } from './logic';
import { DistributionPanel, InteractiveBarChart } from './Charts';
import { Dash, Empty, Guard, KpiCard, MpStatus, Price } from './parts';

const sellerNav = [
  { to: '/boutique/vendeur', label: "Vue d'ensemble", end: true, icon: <BarChart3 size={16} /> },
  { to: '/boutique/vendeur/boutique', label: 'Ma boutique', icon: <Store size={16} /> },
  { to: '/boutique/vendeur/produits', label: 'Mes produits', icon: <Package size={16} /> },
  { to: '/boutique/vendeur/ventes', label: 'Ventes', icon: <ShoppingBag size={16} /> },
  { to: '/boutique/vendeur/alertes', label: 'Alertes stock', icon: <AlertTriangle size={16} /> },
];

export function SellerDashboard() {
  const auth = useAuth();
  const allowed = auth.authenticated && auth.hasRole('SELLER');

  const myShop = useQuery({
    queryKey: ['mp-my-shop', auth.userId],
    queryFn: async () => {
      try {
        return await marketplaceApi.myShop();
      } catch (err) {
        if (err instanceof ApiError && err.status === 404) return null;
        throw err;
      }
    },
    enabled: allowed,
  });

  return (
    <Guard
      allowed={allowed}
      title="Espace vendeur reserve"
      text={
        auth.authenticated
          ? 'Cet espace est reserve aux comptes disposant du role SELLER.'
          : 'Connectez-vous avec un compte vendeur pour acceder au tableau de bord.'
      }
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Connexion
          </button>
        ) : (
          <Link className="btn secondary" to="/boutique/devenir-vendeur">
            Demander une boutique
          </Link>
        )
      }
    >
      {myShop.isLoading && <div className="panel loading">Chargement de votre espace vendeur...</div>}
      {myShop.isError && (
        <div className="panel error" role="alert">
          <h2>Erreur de chargement</h2>
          <p>{apiMessage(myShop.error)}</p>
        </div>
      )}
      {myShop.isSuccess && !myShop.data && (
        <Empty
          title="Aucune boutique associee"
          text="Vous avez le role vendeur mais aucune boutique n'est encore creee pour votre compte."
          action={
            <Link className="btn primary" to="/boutique/devenir-vendeur">
              Creer ma boutique
            </Link>
          }
        />
      )}
      {myShop.isSuccess && myShop.data && <SellerRoutes shop={myShop.data} />}
    </Guard>
  );
}

function SellerRoutes({ shop }: { shop: Seller }) {
  const products = useQuery({
    queryKey: ['mp-seller-products', shop.id],
    queryFn: () => marketplaceApi.products({ sellerId: shop.id }),
  });

  const orders = useQuery({
    queryKey: ['mp-seller-orders', shop.id],
    queryFn: () => marketplaceApi.sellerOrders(shop.id),
  });

  const notifications = useQuery({
    queryKey: ['mp-seller-notifications', shop.id],
    queryFn: () => marketplaceApi.notifications(shop.id),
  });

  return (
    <Dash title={shop.shopName} subtitle={`Boutique #${shop.id} · ${shop.status}`} nav={sellerNav}>
      <div className="module-head" style={{ marginBottom: 4 }}>
        <div>
          <span className="eyebrow">Espace vendeur · {shop.shopName}</span>
          <h1 style={{ margin: '4px 0 0', fontSize: 'clamp(24px, 3vw, 34px)' }}>Tableau de bord</h1>
        </div>
        <MpStatus value={shop.status} />
      </div>

      {shop.status !== 'ACTIVE' && (
        <div className={`mp-alert ${shop.status === 'SUSPENDED' ? 'danger' : 'warn'}`}>
          <span>
            {shop.status === 'PENDING'
              ? "Boutique en attente d'activation par un administrateur. L'ajout/modification de produits est desactive jusqu'a activation."
              : 'Boutique suspendue. La gestion des produits est bloquee.'}
          </span>
        </div>
      )}

      <Routes>
        <Route
          index
          element={
            <SellerOverview
              products={products.data ?? []}
              orders={orders.data ?? []}
              alertsCount={notifications.data?.length ?? 0}
            />
          }
        />
        <Route path="boutique" element={<SellerProfile shop={shop} />} />
        <Route path="produits" element={<SellerProducts shop={shop} products={products.data ?? []} loading={products.isLoading} />} />
        <Route path="ventes" element={<SellerSales orders={orders.data ?? []} loading={orders.isLoading} />} />
        <Route path="alertes" element={<SellerAlerts notifications={notifications.data ?? []} loading={notifications.isLoading} />} />
      </Routes>
    </Dash>
  );
}

function SellerOverview({
  products,
  orders,
  alertsCount,
}: {
  products: Product[];
  orders: { orderId: number; status: string; createdAt: string; grossAmount: number | string; items: unknown[] }[];
  alertsCount: number;
}) {
  const revenue = useMemo(
    () =>
      sumAmounts(
        orders.filter((o) => o.status !== 'CANCELLED' && o.status !== 'REFUNDED').map((o) => o.grossAmount),
      ),
    [orders],
  );
  const lowStockCount = useMemo(() => products.filter((p) => p.lowStock && p.available).length, [products]);
  const outStockCount = useMemo(() => products.filter((p) => !p.available).length, [products]);
  const healthyStockCount = Math.max(0, products.length - lowStockCount - outStockCount);
  const chartPoints = useMemo(() => salesByDay(orders as never), [orders]);

  return (
    <>
      <div className="mp-kpis">
        <KpiCard label="Chiffre d'affaires" value={money(revenue)} hint="Hors annulations" icon={<BarChart3 size={18} />} />
        <KpiCard label="Commandes" value={orders.length} hint="Ventes enregistrees" icon={<ShoppingBag size={18} />} />
        <KpiCard label="Produits" value={products.length} hint={`${products.filter((p) => p.available).length} disponible(s)`} icon={<Package size={18} />} />
        <KpiCard label="Alertes stock" value={lowStockCount + outStockCount} hint={`${alertsCount} alerte(s) serveur`} icon={<AlertTriangle size={18} />} />
      </div>

      <div className="mp-charts-grid">
        <InteractiveBarChart points={chartPoints} caption="Evolution des ventes par jour" unit="DT" />
        <DistributionPanel
          title="Sante du stock"
          items={[
            { label: 'Stock optimal', count: healthyStockCount, color: '#228753' },
            { label: 'Stock faible', count: lowStockCount, color: '#ed6200' },
            { label: 'Rupture', count: outStockCount, color: '#bd321e' },
          ]}
        />
      </div>
    </>
  );
}

function SellerProfile({ shop }: { shop: Seller }) {
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [shopName, setShopName] = useState(shop.shopName);
  const [email, setEmail] = useState(shop.email);
  const [errors, setErrors] = useState<{ shopName?: string; email?: string }>({});
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const updateMutation = useMutation({
    mutationFn: () => marketplaceApi.updateShop(shop.id, { shopName: shopName.trim(), email: email.trim() }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-my-shop', auth.userId] });
      setToast({ message: 'Profil de la boutique mis a jour.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const next: { shopName?: string; email?: string } = {};
    if (!shopName.trim()) next.shopName = 'Nom obligatoire.';
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) next.email = 'Email valide obligatoire.';
    setErrors(next);
    if (Object.keys(next).length > 0) return;
    updateMutation.mutate();
  };

  return (
    <section className="panel" style={{ margin: 0, maxWidth: 640 }}>
      <h2 style={{ marginTop: 0 }}>Informations de la boutique</h2>
      <form onSubmit={submit} style={{ display: 'grid', gap: 14 }}>
        <Field label="Nom de la boutique" required error={errors.shopName}>
          <input value={shopName} onChange={(e) => setShopName(e.target.value)} />
        </Field>
        <Field label="Email de contact" required error={errors.email}>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <button type="submit" className="btn primary" disabled={updateMutation.isPending}>
          {updateMutation.isPending ? 'Enregistrement...' : 'Mettre a jour'}
        </button>
      </form>
      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </section>
  );
}

function SellerProducts({ shop, products, loading }: { shop: Seller; products: Product[]; loading: boolean }) {
  const queryClient = useQueryClient();
  const categories = useQuery({ queryKey: ['mp-categories'], queryFn: marketplaceApi.categories });
  const [editing, setEditing] = useState<Product | 'new' | null>(null);
  const [deleting, setDeleting] = useState<Product | null>(null);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const canWrite = shop.status === 'ACTIVE';

  const saveMutation = useMutation({
    mutationFn: (payload: { id?: number; body: ProductInput }) =>
      payload.id ? marketplaceApi.updateProduct(payload.id, payload.body) : marketplaceApi.createProduct(payload.body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-seller-products', shop.id] });
      void queryClient.invalidateQueries({ queryKey: ['mp-products'] });
      setEditing(null);
      setToast({ message: 'Produit enregistre.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => marketplaceApi.deleteProduct(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-seller-products', shop.id] });
      void queryClient.invalidateQueries({ queryKey: ['mp-products'] });
      setDeleting(null);
      setToast({ message: 'Produit supprime.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  return (
    <>
      <div className="card-heading">
        <h2 style={{ margin: 0 }}>Catalogue de la boutique ({products.length})</h2>
        <button type="button" className="btn primary mp-btn-sm" disabled={!canWrite} onClick={() => setEditing('new')}>
          <Plus size={16} style={{ marginRight: 5 }} />
          Ajouter un produit
        </button>
      </div>

      {loading && <div className="panel loading">Chargement des produits...</div>}
      {!loading && products.length === 0 && (
        <Empty
          title="Aucun produit"
          text="Ajoutez votre premier produit pour commencer a vendre sur PAWRADISE."
        />
      )}

      {!loading && products.length > 0 && (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>Produit</th>
                <th>Categorie</th>
                <th>Prix</th>
                <th>Stock</th>
                <th>Statut</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {products.map((p) => (
                <tr key={p.id}>
                  <td>
                    <strong>{p.name}</strong>
                  </td>
                  <td>{p.categoryName || '—'}</td>
                  <td>
                    <Price value={p.price} />
                  </td>
                  <td>
                    {p.stockQuantity}{' '}
                    {p.lowStock && <span className="status-badge status-warn">Faible</span>}
                  </td>
                  <td>
                    <span className={`status-badge ${p.available ? 'status-ok' : 'status-danger'}`}>
                      {p.available ? 'Disponible' : 'Rupture'}
                    </span>
                  </td>
                  <td>
                    <div className="mp-table-actions">
                      <button
                        type="button"
                        className="btn secondary mp-btn-sm"
                        disabled={!canWrite}
                        onClick={() => setEditing(p)}
                      >
                        <Edit3 size={14} />
                      </button>
                      <button
                        type="button"
                        className="btn secondary mp-btn-sm"
                        disabled={!canWrite}
                        onClick={() => setDeleting(p)}
                      >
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
        <ProductFormModal
          sellerId={shop.id}
          initial={editing === 'new' ? null : editing}
          categories={categories.data ?? []}
          saving={saveMutation.isPending}
          onClose={() => setEditing(null)}
          onSubmit={(body) => saveMutation.mutate({ id: editing === 'new' ? undefined : editing.id, body })}
        />
      )}

      {deleting && (
        <ConfirmDialog
          title="Supprimer le produit"
          message={`Supprimer definitivement "${deleting.name}" ?`}
          confirmLabel="Supprimer"
          onCancel={() => setDeleting(null)}
          onConfirm={() => deleteMutation.mutate(deleting.id)}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </>
  );
}

function ProductFormModal({
  sellerId,
  initial,
  categories,
  saving,
  onClose,
  onSubmit,
}: {
  sellerId: number;
  initial: Product | null;
  categories: { id: number; name: string }[];
  saving: boolean;
  onClose: () => void;
  onSubmit: (body: ProductInput) => void;
}) {
  const [name, setName] = useState(initial?.name ?? '');
  const [price, setPrice] = useState(initial ? String(initial.price) : '');
  const [stockQuantity, setStockQuantity] = useState(initial ? String(initial.stockQuantity) : '10');
  const [lowStockThreshold, setLowStockThreshold] = useState('5');
  const [categoryId, setCategoryId] = useState(initial ? String(initial.categoryId) : String(categories[0]?.id ?? ''));
  const [targetAnimal, setTargetAnimal] = useState<string>(initial?.targetAnimal ?? 'DOG');
  const [imageUrl, setImageUrl] = useState(initial?.imageUrl ?? '');
  const [description, setDescription] = useState(initial?.description ?? '');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    const numPrice = Number(price);
    const numStock = Number(stockQuantity);
    const numThresh = Number(lowStockThreshold);
    const numCat = Number(categoryId);

    if (!name.trim()) next.name = 'Nom obligatoire.';
    if (!Number.isFinite(numPrice) || numPrice < 0.01) next.price = 'Prix >= 0.01 DT requis.';
    if (!Number.isInteger(numStock) || numStock < 0) next.stockQuantity = 'Stock >= 0 requis.';
    if (!Number.isInteger(numThresh) || numThresh < 0) next.lowStockThreshold = 'Seuil >= 0 requis.';
    if (!Number.isFinite(numCat) || numCat <= 0) next.categoryId = 'Categorie obligatoire.';

    setErrors(next);
    if (Object.keys(next).length > 0) return;

    onSubmit({
      name: name.trim(),
      description: description.trim(),
      price: numPrice,
      imageUrl: imageUrl.trim(),
      targetAnimal: (targetAnimal || null) as TargetAnimal | null,
      stockQuantity: numStock,
      lowStockThreshold: numThresh,
      sellerId,
      categoryId: numCat,
    });
  };

  return (
    <Modal title={initial ? `Modifier : ${initial.name}` : 'Nouveau produit'} onClose={onClose} wide>
      <form onSubmit={submit} className="mp-form-grid">
        <Field label="Nom du produit" required error={errors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Prix (DT)" required error={errors.price}>
          <input type="number" step="0.01" min="0.01" value={price} onChange={(e) => setPrice(e.target.value)} />
        </Field>
        <Field label="Stock" required error={errors.stockQuantity}>
          <input type="number" min="0" value={stockQuantity} onChange={(e) => setStockQuantity(e.target.value)} />
        </Field>
        <Field label="Seuil stock faible" required error={errors.lowStockThreshold}>
          <input type="number" min="0" value={lowStockThreshold} onChange={(e) => setLowStockThreshold(e.target.value)} />
        </Field>
        <Select label="Categorie" value={categoryId} error={errors.categoryId} onChange={(e) => setCategoryId(e.target.value)}>
          <option value="">Choisir...</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </Select>
        <Select label="Animal cible" value={targetAnimal} onChange={(e) => setTargetAnimal(e.target.value)}>
          <option value="">Tous</option>
          {animals.map((a) => (
            <option key={a.id} value={a.id}>
              {a.label}
            </option>
          ))}
        </Select>
        <div className="full">
          <Field label="URL de l'image">
            <input value={imageUrl} onChange={(e) => setImageUrl(e.target.value)} placeholder="https://..." />
          </Field>
        </div>
        <div className="full">
          <Textarea label="Description" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>
        <div className="full dialog-actions" style={{ padding: 0, justifyContent: 'flex-end' }}>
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

function SellerSales({
  orders,
  loading,
}: {
  orders: { orderId: number; status: string; createdAt: string; grossAmount: number | string; items: { productName: string; quantity: number; subtotal: number | string }[] }[];
  loading: boolean;
}) {
  if (loading) return <div className="panel loading">Chargement des ventes...</div>;
  if (orders.length === 0) {
    return <Empty title="Aucune vente" text="Vos futures commandes apparaitront ici automatiquement." />;
  }

  return (
    <div className="mp-table-wrap">
      <table className="mp-table">
        <thead>
          <tr>
            <th>Commande</th>
            <th>Date</th>
            <th>Articles</th>
            <th>Statut</th>
            <th>Montant brut</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.orderId}>
              <td>
                <strong>#{order.orderId}</strong>
              </td>
              <td>{when(order.createdAt)}</td>
              <td>
                {order.items.map((item, i) => (
                  <div key={i} style={{ fontSize: 13 }}>
                    {item.productName} × {item.quantity}
                  </div>
                ))}
              </td>
              <td>
                <MpStatus value={order.status} />
              </td>
              <td>
                <Price value={order.grossAmount} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function SellerAlerts({
  notifications,
  loading,
}: {
  notifications: { id: number; productName: string; currentStock: number; threshold: number; suggestedRestockQty: number; message: string | null; createdAt: string | null }[];
  loading: boolean;
}) {
  if (loading) return <div className="panel loading">Chargement des alertes...</div>;
  if (notifications.length === 0) {
    return <Empty title="Aucune alerte stock" text="Tous vos produits ont un niveau de stock suffisant." />;
  }

  return (
    <div style={{ display: 'grid', gap: 12 }}>
      {notifications.map((n) => (
        <article key={n.id} className="mp-alert warn">
          <div>
            <strong>{n.productName}</strong>
            <p style={{ margin: '4px 0 0', fontSize: 13.5 }}>
              {n.message || `Stock actuel : ${n.currentStock} (seuil : ${n.threshold}). Reapprovisionnement suggere : +${n.suggestedRestockQty}.`}
            </p>
          </div>
          <span className="muted" style={{ fontSize: 12 }}>
            {when(n.createdAt)}
          </span>
        </article>
      ))}
    </div>
  );
}
