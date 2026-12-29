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
  { to: '/boutique/vendeur', label: 'Overview', end: true, icon: <BarChart3 size={16} /> },
  { to: '/boutique/vendeur/boutique', label: 'My shop', icon: <Store size={16} /> },
  { to: '/boutique/vendeur/produits', label: 'My products', icon: <Package size={16} /> },
  { to: '/boutique/vendeur/ventes', label: 'Sales', icon: <ShoppingBag size={16} /> },
  { to: '/boutique/vendeur/alertes', label: 'Stock alerts', icon: <AlertTriangle size={16} /> },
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
      title="Restricted seller space"
      text={
        auth.authenticated
          ? 'This space is reserved for accounts with the SELLER role.'
          : 'Sign in with a seller account to access the dashboard.'
      }
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Sign in
          </button>
        ) : (
          <Link className="btn secondary" to="/boutique/devenir-vendeur">
            Apply for a shop
          </Link>
        )
      }
    >
      {myShop.isLoading && <div className="panel loading">Loading your seller space...</div>}
      {myShop.isError && (
        <div className="panel error" role="alert">
          <h2>Loading error</h2>
          <p>{apiMessage(myShop.error)}</p>
        </div>
      )}
      {myShop.isSuccess && !myShop.data && (
        <Empty
          title="No shop linked"
          text="You have the seller role, but no shop has been created for your account yet."
          action={
            <Link className="btn primary" to="/boutique/devenir-vendeur">
              Create my shop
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
    <Dash title={shop.shopName} subtitle={shop.status} nav={sellerNav}>
      <div className="module-head" style={{ marginBottom: 4 }}>
        <div>
          <span className="eyebrow">Seller space · {shop.shopName}</span>
          <h1 style={{ margin: '4px 0 0', fontSize: 'clamp(24px, 3vw, 34px)' }}>Dashboard</h1>
        </div>
        <MpStatus value={shop.status} />
      </div>

      {shop.status !== 'ACTIVE' && (
        <div className={`mp-alert ${shop.status === 'SUSPENDED' ? 'danger' : 'warn'}`}>
          <span>
            {shop.status === 'PENDING'
              ? 'Shop awaiting administrator activation. Adding or editing products is disabled until activation.'
              : 'Shop suspended. Product management is disabled.'}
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
        <KpiCard label="Revenue" value={money(revenue)} hint="Excluding cancellations" icon={<BarChart3 size={18} />} />
        <KpiCard label="Orders" value={orders.length} hint="Recorded sales" icon={<ShoppingBag size={18} />} />
        <KpiCard label="Products" value={products.length} hint={`${products.filter((p) => p.available).length} available`} icon={<Package size={18} />} />
        <KpiCard label="Stock alerts" value={lowStockCount + outStockCount} hint={`${alertsCount} server alert(s)`} icon={<AlertTriangle size={18} />} />
      </div>

      <div className="mp-charts-grid">
        <InteractiveBarChart points={chartPoints} caption="Daily sales trend" unit="DT" />
        <DistributionPanel
          title="Stock health"
          items={[
            { label: 'Healthy stock', count: healthyStockCount, color: '#228753' },
            { label: 'Low stock', count: lowStockCount, color: '#ed6200' },
            { label: 'Out of stock', count: outStockCount, color: '#bd321e' },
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
      setToast({ message: 'Shop profile updated.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const next: { shopName?: string; email?: string } = {};
    if (!shopName.trim()) next.shopName = 'Name is required.';
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) next.email = 'Valid email is required.';
    setErrors(next);
    if (Object.keys(next).length > 0) return;
    updateMutation.mutate();
  };

  return (
    <section className="panel" style={{ margin: 0, maxWidth: 640 }}>
      <h2 style={{ marginTop: 0 }}>Shop information</h2>
      <form onSubmit={submit} style={{ display: 'grid', gap: 14 }}>
        <Field label="Shop name" required error={errors.shopName}>
          <input value={shopName} onChange={(e) => setShopName(e.target.value)} />
        </Field>
        <Field label="Contact email" required error={errors.email}>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <button type="submit" className="btn primary" disabled={updateMutation.isPending}>
          {updateMutation.isPending ? 'Saving...' : 'Update'}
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
      setToast({ message: 'Product saved.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => marketplaceApi.deleteProduct(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-seller-products', shop.id] });
      void queryClient.invalidateQueries({ queryKey: ['mp-products'] });
      setDeleting(null);
      setToast({ message: 'Product deleted.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  return (
    <>
      <div className="card-heading">
        <h2 style={{ margin: 0 }}>Shop catalog ({products.length})</h2>
        <button type="button" className="btn primary mp-btn-sm" disabled={!canWrite} onClick={() => setEditing('new')}>
          <Plus size={16} style={{ marginRight: 5 }} />
          Add product
        </button>
      </div>

      {loading && <div className="panel loading">Loading products...</div>}
      {!loading && products.length === 0 && (
        <Empty
          title="No products"
          text="Add your first product to start selling on PAWRADISE."
        />
      )}

      {!loading && products.length > 0 && (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>Product</th>
                <th>Category</th>
                <th>Price</th>
                <th>Stock</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {products.map((p) => (
                <tr key={p.id}>
                  <td>
                    <strong>{p.name}</strong>
                  </td>
                  <td>{p.categoryName || '-'}</td>
                  <td>
                    <Price value={p.price} />
                  </td>
                  <td>
                    {p.stockQuantity}{' '}
                    {p.lowStock && <span className="status-badge status-warn">Low</span>}
                  </td>
                  <td>
                    <span className={`status-badge ${p.available ? 'status-ok' : 'status-danger'}`}>
                      {p.available ? 'Available' : 'Out of stock'}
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
          title="Delete product"
          message={`Permanently delete "${deleting.name}"?`}
          confirmLabel="Delete"
          onCancel={() => setDeleting(null)}
          onConfirm={() => deleteMutation.mutate(deleting.id)}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </>
  );
}

const PRODUCT_PHOTO_PRESETS = [
  { url: '/assets/marketplace/dog-kibble.jpg', label: 'Dog kibble' },
  { url: '/assets/marketplace/cat-food.jpg', label: 'Cat food' },
  { url: '/assets/marketplace/puppy-treats.jpg', label: 'Dog treats' },
  { url: '/assets/marketplace/dog-leash.jpg', label: 'Dog leash' },
  { url: '/assets/marketplace/dog-harness.jpg', label: 'Dog harness' },
  { url: '/assets/marketplace/dog-collar.jpg', label: 'Dog collar' },
];

function compressImageFile(file: File, maxSize = 800, quality = 0.78): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Could not read the selected image.'));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error('Unsupported image format.'));
      img.onload = () => {
        const scale = Math.min(1, maxSize / Math.max(img.width, img.height));
        const width = Math.max(1, Math.round(img.width * scale));
        const height = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          reject(new Error('Canvas is unavailable in this browser.'));
          return;
        }
        ctx.drawImage(img, 0, 0, width, height);
        resolve(canvas.toDataURL('image/jpeg', quality));
      };
      img.src = String(reader.result);
    };
    reader.readAsDataURL(file);
  });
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
  const [uploadError, setUploadError] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setUploadError('Please choose an image file (JPG, PNG, WebP).');
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      setUploadError('Image is too large (max 10 MB).');
      return;
    }
    try {
      setUploadError('');
      const dataUrl = await compressImageFile(file);
      setImageUrl(dataUrl);
    } catch (err) {
      setUploadError(err instanceof Error ? err.message : 'Failed to load image.');
    }
  };

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    const numPrice = Number(price);
    const numStock = Number(stockQuantity);
    const numThresh = Number(lowStockThreshold);
    const numCat = Number(categoryId);

    if (!name.trim()) next.name = 'Name is required.';
    if (!Number.isFinite(numPrice) || numPrice < 0.01) next.price = 'Price >= 0.01 DT required.';
    if (!Number.isInteger(numStock) || numStock < 0) next.stockQuantity = 'Stock >= 0 required.';
    if (!Number.isInteger(numThresh) || numThresh < 0) next.lowStockThreshold = 'Threshold >= 0 required.';
    if (!Number.isFinite(numCat) || numCat <= 0) next.categoryId = 'Category is required.';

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
    <Modal title={initial ? `Edit: ${initial.name}` : 'New product'} onClose={onClose} wide>
      <form onSubmit={submit} className="mp-form-grid">
        <Field label="Product name" required error={errors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Price (DT)" required error={errors.price}>
          <input type="number" step="0.01" min="0.01" value={price} onChange={(e) => setPrice(e.target.value)} />
        </Field>
        <Field label="Stock" required error={errors.stockQuantity}>
          <input type="number" min="0" value={stockQuantity} onChange={(e) => setStockQuantity(e.target.value)} />
        </Field>
        <Field label="Low stock threshold" required error={errors.lowStockThreshold}>
          <input type="number" min="0" value={lowStockThreshold} onChange={(e) => setLowStockThreshold(e.target.value)} />
        </Field>
        <Select label="Category" value={categoryId} error={errors.categoryId} onChange={(e) => setCategoryId(e.target.value)}>
          <option value="">Select...</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </Select>
        <Select label="Target animal" value={targetAnimal} onChange={(e) => setTargetAnimal(e.target.value)}>
          <option value="">All</option>
          {animals.map((a) => (
            <option key={a.id} value={a.id}>
              {a.label}
            </option>
          ))}
        </Select>
        <div className="full">
          <div className="mp-photo-picker-head">
            <span>Product photo</span>
            {imageUrl && (
              <button type="button" className="mp-photo-clear" onClick={() => setImageUrl('')}>
                Remove photo
              </button>
            )}
          </div>
          <label className="mp-photo-upload">
            <input type="file" accept="image/*" onChange={handleFileChange} />
            {imageUrl ? (
              <div className="mp-photo-upload-preview">
                <img src={imageUrl} alt="Selected product preview" />
                <div>
                  <strong>Photo selected</strong>
                  <span>Click to replace from your gallery</span>
                </div>
              </div>
            ) : (
              <div className="mp-photo-upload-empty">
                <strong>Choose a photo from your device</strong>
                <span>JPG, PNG or WebP · automatically optimized</span>
              </div>
            )}
          </label>
          {uploadError && <small className="mp-field-error">{uploadError}</small>}
          <p className="mp-photo-or">or pick a studio photo:</p>
          <div className="mp-photo-picker" role="radiogroup" aria-label="Choose a product photo">
            {PRODUCT_PHOTO_PRESETS.map((preset) => {
              const selected = imageUrl === preset.url;
              return (
                <button
                  key={preset.url}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  className={`mp-photo-option ${selected ? 'selected' : ''}`}
                  onClick={() => setImageUrl(preset.url)}
                >
                  <img src={preset.url} alt={preset.label} />
                  <span>{preset.label}</span>
                </button>
              );
            })}
          </div>
        </div>
        <div className="full">
          <Textarea label="Description" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>
        <div className="full dialog-actions" style={{ padding: 0, justifyContent: 'flex-end' }}>
          <button type="button" className="btn secondary" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" className="btn primary" disabled={saving}>
            {saving ? 'Saving...' : 'Save'}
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
  if (loading) return <div className="panel loading">Loading sales...</div>;
  if (orders.length === 0) {
    return <Empty title="No sales yet" text="Your upcoming orders will appear here automatically." />;
  }

  return (
    <div className="mp-table-wrap">
      <table className="mp-table">
        <thead>
          <tr>
            <th>Date</th>
            <th>Items</th>
            <th>Status</th>
            <th>Gross amount</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.orderId}>
              <td>{when(order.createdAt)}</td>
              <td>
                {order.items.map((item, i) => (
                  <div key={i} style={{ fontSize: 13 }}>
                    {item.productName} x {item.quantity}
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
  if (loading) return <div className="panel loading">Loading alerts...</div>;
  if (notifications.length === 0) {
    return <Empty title="No stock alerts" text="All your products have sufficient stock levels." />;
  }

  return (
    <div style={{ display: 'grid', gap: 12 }}>
      {notifications.map((n) => (
        <article key={n.id} className="mp-alert warn">
          <div>
            <strong>{n.productName}</strong>
            <p style={{ margin: '4px 0 0', fontSize: 13.5 }}>
              {n.message || `Current stock: ${n.currentStock} (threshold: ${n.threshold}). Suggested restock: +${n.suggestedRestockQty}.`}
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
