import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ShieldCheck, ShoppingBag, Store, Truck } from 'lucide-react';
import { marketplaceApi, type Product } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Toast } from '../../components/ui';
import { apiMessage } from './logic';
import { labelOf } from './labels';
import { Price } from './parts';

export function ProductDetail() {
  const { id } = useParams();
  const productId = Number(id);
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [quantity, setQuantity] = useState(1);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const product = useQuery({
    queryKey: ['mp-product', productId],
    queryFn: () => marketplaceApi.product(productId),
    enabled: Number.isFinite(productId) && productId > 0,
  });

  const item: Product | undefined = product.data;

  const related = useQuery({
    queryKey: ['mp-related', item?.categoryId],
    queryFn: () => marketplaceApi.products({ categoryId: item!.categoryId }),
    enabled: Boolean(item?.categoryId),
  });

  const addMutation = useMutation({
    mutationFn: () => {
      if (!auth.userId) throw new Error('Sign-in required');
      return marketplaceApi.addCartItem(auth.userId, { productId, quantity });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      setToast({ message: `${quantity} item(s) added to cart.`, kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  if (product.isLoading) {
    return (
      <div className="panel loading" aria-live="polite">
        Loading product...
      </div>
    );
  }

  if (product.isError || !item) {
    return (
      <div className="panel error" role="alert">
        <h2>Product not found</h2>
        <p>{product.isError ? apiMessage(product.error) : 'Invalid product ID.'}</p>
        <Link className="btn secondary" to="/boutique">
          Back to catalog
        </Link>
      </div>
    );
  }

  const maxQty = Math.max(1, item.stockQuantity);
  const relatedItems = ((related.data ?? []) as Product[]).filter((p) => p.id !== item.id).slice(0, 4);

  return (
    <div style={{ display: 'grid', gap: 20 }}>
      <div className="card-heading" style={{ flexWrap: 'wrap' }}>
        <nav className="mp-breadcrumb" aria-label="Breadcrumb">
          <Link to="/boutique">Marketplace</Link>
          <span>/</span>
          <span>{item.categoryName || 'Catalog'}</span>
          <span>/</span>
          <strong>{item.name}</strong>
        </nav>
        <Link className="btn secondary mp-btn-sm" to="/boutique">
          <ArrowLeft size={15} style={{ marginRight: 6 }} />
          Back
        </Link>
      </div>

      <section className="mp-detail-grid">
        <div className="mp-detail-photo">
          {item.imageUrl ? <img src={item.imageUrl} alt={item.name} /> : <span aria-hidden="true">🐾</span>}
        </div>

        <div className="mp-detail-info">
          <div className="card-heading">
            <span className="mp-card-category">{item.categoryName || 'PAWRADISE Catalog'}</span>
            <span className={`status-badge ${item.available ? 'status-ok' : 'status-danger'}`}>
              {item.available ? 'Available' : 'Unavailable'}
            </span>
          </div>

          <h1>{item.name}</h1>
          <div className="mp-detail-price">
            <Price value={item.price} />
          </div>

          <div className="mp-meta-pills">
            <span className="mp-meta-pill">Shop: {item.shopName || `#${item.sellerId}`}</span>
            {item.targetAnimal && <span className="mp-meta-pill">Animal: {labelOf(item.targetAnimal)}</span>}
            <span className="mp-meta-pill">Stock: {item.stockQuantity} unit(s)</span>
          </div>

          {item.lowStock && item.available && (
            <div className="mp-alert warn">
              <span>Low stock: only {item.stockQuantity} unit(s) remaining.</span>
            </div>
          )}

          <p style={{ lineHeight: 1.65, color: 'var(--text)', margin: '4px 0' }}>
            {item.description || 'No detailed description provided by the seller.'}
          </p>

          {item.available ? (
            auth.authenticated ? (
              auth.hasRole('BUYER', 'SELLER') ? (
                <div className="mp-qty-row">
                  <div className="mp-qty-control" aria-label="Quantity">
                    <button
                      type="button"
                      onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                      disabled={quantity <= 1}
                    >
                      -
                    </button>
                    <span>{quantity}</span>
                    <button
                      type="button"
                      onClick={() => setQuantity((q) => Math.min(maxQty, q + 1))}
                      disabled={quantity >= maxQty}
                    >
                      +
                    </button>
                  </div>
                  <button
                    type="button"
                    className="btn primary"
                    disabled={addMutation.isPending}
                    onClick={() => addMutation.mutate()}
                  >
                    <ShoppingBag size={16} style={{ marginRight: 8 }} />
                    {addMutation.isPending ? 'Adding...' : 'Add to cart'}
                  </button>
                  <Link className="btn secondary" to="/boutique/panier">
                    View cart
                  </Link>
                </div>
              ) : (
                <div className="mp-alert warn">
                  <span>Your current role does not allow cart purchases.</span>
                </div>
              )
            ) : (
              <div className="mp-alert">
                <span>Sign in to add this product to your cart.</span>
                <button type="button" className="btn primary mp-btn-sm" onClick={auth.login}>
                  Sign in
                </button>
              </div>
            )
          ) : (
            <div className="mp-alert danger">
              <span>This product is currently out of stock.</span>
            </div>
          )}

          <div className="mp-trust-grid">
            <div className="mp-trust-item">
              <Truck size={16} color="var(--orange)" />
              <span>Tracked delivery</span>
            </div>
            <div className="mp-trust-item">
              <ShieldCheck size={16} color="var(--orange)" />
              <span>Secure payment</span>
            </div>
            <div className="mp-trust-item">
              <Store size={16} color="var(--orange)" />
              <span>Verified seller</span>
            </div>
          </div>
        </div>
      </section>

      {relatedItems.length > 0 && (
        <section style={{ marginTop: 10 }}>
          <h2 style={{ marginBottom: 12 }}>In the same category</h2>
          <div className="mp-grid">
            {relatedItems.map((rel) => (
              <article key={rel.id} className="mp-card">
                <Link to={`/boutique/produit/${rel.id}`} className="mp-photo">
                  {rel.imageUrl ? <img src={rel.imageUrl} alt={rel.name} /> : <span aria-hidden="true">🐾</span>}
                </Link>
                <div className="mp-card-body">
                  <h2>
                    <Link to={`/boutique/produit/${rel.id}`}>{rel.name}</Link>
                  </h2>
                  <div className="mp-card-footer">
                    <Price value={rel.price} />
                    <Link className="btn secondary mp-btn-sm" to={`/boutique/produit/${rel.id}`}>
                      View
                    </Link>
                  </div>
                </div>
              </article>
            ))}
          </div>
        </section>
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </div>
  );
}
