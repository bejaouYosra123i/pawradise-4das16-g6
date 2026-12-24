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
      if (!auth.userId) throw new Error('Connexion requise');
      return marketplaceApi.addCartItem(auth.userId, { productId, quantity });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      setToast({ message: `${quantity} article(s) ajoute(s) au panier.`, kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  if (product.isLoading) {
    return (
      <div className="panel loading" aria-live="polite">
        Chargement du produit...
      </div>
    );
  }

  if (product.isError || !item) {
    return (
      <div className="panel error" role="alert">
        <h2>Produit introuvable</h2>
        <p>{product.isError ? apiMessage(product.error) : 'Identifiant invalide.'}</p>
        <Link className="btn secondary" to="/boutique">
          Retour au catalogue
        </Link>
      </div>
    );
  }

  const maxQty = Math.max(1, item.stockQuantity);
  const relatedItems = ((related.data ?? []) as Product[]).filter((p) => p.id !== item.id).slice(0, 4);

  return (
    <div style={{ display: 'grid', gap: 20 }}>
      <div className="card-heading" style={{ flexWrap: 'wrap' }}>
        <nav className="mp-breadcrumb" aria-label="Fil d'Ariane">
          <Link to="/boutique">Boutique</Link>
          <span>/</span>
          <span>{item.categoryName || 'Catalogue'}</span>
          <span>/</span>
          <strong>{item.name}</strong>
        </nav>
        <Link className="btn secondary mp-btn-sm" to="/boutique">
          <ArrowLeft size={15} style={{ marginRight: 6 }} />
          Retour
        </Link>
      </div>

      <section className="mp-detail-grid">
        <div className="mp-detail-photo">
          {item.imageUrl ? <img src={item.imageUrl} alt={item.name} /> : <span aria-hidden="true">🐾</span>}
        </div>

        <div className="mp-detail-info">
          <div className="card-heading">
            <span className="mp-card-category">{item.categoryName || 'Catalogue PAWRADISE'}</span>
            <span className={`status-badge ${item.available ? 'status-ok' : 'status-danger'}`}>
              {item.available ? 'Disponible' : 'Indisponible'}
            </span>
          </div>

          <h1>{item.name}</h1>
          <div className="mp-detail-price">
            <Price value={item.price} />
          </div>

          <div className="mp-meta-pills">
            <span className="mp-meta-pill">Boutique : {item.shopName || `#${item.sellerId}`}</span>
            {item.targetAnimal && <span className="mp-meta-pill">Animal : {labelOf(item.targetAnimal)}</span>}
            <span className="mp-meta-pill">Stock : {item.stockQuantity} unite(s)</span>
          </div>

          {item.lowStock && item.available && (
            <div className="mp-alert warn">
              <span>Stock faible : plus que {item.stockQuantity} unite(s) disponible(s).</span>
            </div>
          )}

          <p style={{ lineHeight: 1.65, color: 'var(--text)', margin: '4px 0' }}>
            {item.description || 'Aucune description detaillee fournie par le vendeur.'}
          </p>

          {item.available ? (
            auth.authenticated ? (
              auth.hasRole('BUYER', 'SELLER') ? (
                <div className="mp-qty-row">
                  <div className="mp-qty-control" aria-label="Quantite">
                    <button
                      type="button"
                      onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                      disabled={quantity <= 1}
                    >
                      −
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
                    {addMutation.isPending ? 'Ajout...' : 'Ajouter au panier'}
                  </button>
                  <Link className="btn secondary" to="/boutique/panier">
                    Voir le panier
                  </Link>
                </div>
              ) : (
                <div className="mp-alert warn">
                  <span>Votre role actuel ne permet pas l'achat depuis le panier.</span>
                </div>
              )
            ) : (
              <div className="mp-alert">
                <span>Connectez-vous pour ajouter ce produit a votre panier.</span>
                <button type="button" className="btn primary mp-btn-sm" onClick={auth.login}>
                  Connexion
                </button>
              </div>
            )
          ) : (
            <div className="mp-alert danger">
              <span>Ce produit est actuellement en rupture de stock.</span>
            </div>
          )}

          <div className="mp-trust-grid">
            <div className="mp-trust-item">
              <Truck size={16} color="var(--orange)" />
              <span>Livraison suivie</span>
            </div>
            <div className="mp-trust-item">
              <ShieldCheck size={16} color="var(--orange)" />
              <span>Paiement securise</span>
            </div>
            <div className="mp-trust-item">
              <Store size={16} color="var(--orange)" />
              <span>Vendeur verifie</span>
            </div>
          </div>
        </div>
      </section>

      {relatedItems.length > 0 && (
        <section style={{ marginTop: 10 }}>
          <h2 style={{ marginBottom: 12 }}>Dans la meme categorie</h2>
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
                      Voir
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
