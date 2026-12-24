import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CreditCard, ShoppingCart, Trash2, Truck } from 'lucide-react';
import { marketplaceApi, type CartItem, type Order, type PaymentMethod } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Field, Toast } from '../../components/ui';
import { apiMessage, planQuantity } from './logic';
import { Empty, Guard, Price } from './parts';

export function CartPage() {
  const auth = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [shippingAddress, setShippingAddress] = useState('');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('CARD_TEST');
  const [addressError, setAddressError] = useState<string | undefined>();
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const allowed = auth.authenticated && auth.hasRole('BUYER', 'SELLER');

  const cart = useQuery({
    queryKey: ['mp-cart', auth.userId],
    queryFn: () => marketplaceApi.cart(auth.userId!),
    enabled: allowed && Boolean(auth.userId),
  });

  const qtyMutation = useMutation({
    mutationFn: async ({ item, next }: { item: CartItem; next: number }) => {
      const userId = auth.userId!;
      const plan = planQuantity(item.quantity, next);
      if (plan.type === 'noop') return cart.data!;
      if (plan.type === 'remove') return marketplaceApi.removeCartItem(userId, item.id);
      if (plan.type === 'add') return marketplaceApi.addCartItem(userId, { productId: item.productId, quantity: plan.quantity });
      await marketplaceApi.removeCartItem(userId, item.id);
      return marketplaceApi.addCartItem(userId, { productId: item.productId, quantity: plan.quantity });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const checkoutMutation = useMutation({
    mutationFn: () =>
      marketplaceApi.checkout(auth.userId!, {
        shippingAddress: shippingAddress.trim(),
        paymentMethod,
      }),
    onSuccess: async (order: Order) => {
      await queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      await queryClient.invalidateQueries({ queryKey: ['mp-orders', auth.userId] });
      if (paymentMethod === 'CARD_TEST') {
        try {
          await marketplaceApi.pay(order.id);
          await queryClient.invalidateQueries({ queryKey: ['mp-orders', auth.userId] });
          setToast({ message: `Commande #${order.id} validee et payee.`, kind: 'success' });
        } catch (err) {
          setToast({ message: `Commande #${order.id} creee, paiement en attente : ${apiMessage(err)}`, kind: 'error' });
        }
      } else {
        setToast({ message: `Commande #${order.id} confirmee (paiement a la livraison).`, kind: 'success' });
      }
      window.setTimeout(() => navigate('/boutique/commandes'), 900);
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const handleCheckout = (event: React.FormEvent) => {
    event.preventDefault();
    if (!shippingAddress.trim()) {
      setAddressError('Adresse de livraison obligatoire.');
      return;
    }
    setAddressError(undefined);
    checkoutMutation.mutate();
  };

  const items: CartItem[] = cart.data?.items ?? [];

  return (
    <Guard
      allowed={allowed}
      title="Acces au panier restreint"
      text={
        auth.authenticated
          ? 'Votre role actuel ne dispose pas des droits acheteur/vendeur pour utiliser le panier.'
          : 'Connectez-vous pour consulter votre panier et passer commande.'
      }
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Connexion
          </button>
        ) : undefined
      }
    >
      <header className="module-head">
        <div>
          <span className="eyebrow">Espace acheteur</span>
          <h1>Mon panier</h1>
          <p>Verifiez vos articles et validez votre commande en toute securite.</p>
        </div>
        <Link className="btn secondary" to="/boutique">
          Continuer mes achats
        </Link>
      </header>

      {cart.isLoading && <div className="panel loading">Chargement du panier...</div>}
      {cart.isError && (
        <div className="panel error" role="alert">
          <h2>Impossible de charger le panier</h2>
          <p>{apiMessage(cart.error)}</p>
          <button type="button" className="btn secondary" onClick={() => cart.refetch()}>
            Reessayer
          </button>
        </div>
      )}

      {cart.isSuccess && items.length === 0 && (
        <Empty
          title="Votre panier est vide"
          text="Explorez le catalogue PAWRADISE pour ajouter des produits."
          action={
            <Link className="btn primary" to="/boutique">
              <ShoppingCart size={16} style={{ marginRight: 6 }} />
              Parcourir la boutique
            </Link>
          }
        />
      )}

      {cart.isSuccess && items.length > 0 && (
        <div className="mp-cart-layout">
          <section className="panel" style={{ margin: 0 }}>
            <h2 style={{ marginTop: 0 }}>Articles ({items.length})</h2>
            {items.map((item) => (
              <div key={item.id} className="mp-cart-item">
                <div style={{ display: 'grid', gap: 4 }}>
                  <Link to={`/boutique/produit/${item.productId}`} style={{ fontWeight: 750 }}>
                    {item.productName}
                  </Link>
                  <span className="muted" style={{ fontSize: 13 }}>
                    Prix unitaire : <Price value={item.unitPrice} />
                  </span>
                </div>

                <div className="mp-card-actions">
                  <div className="mp-qty-control">
                    <button
                      type="button"
                      disabled={qtyMutation.isPending}
                      onClick={() => qtyMutation.mutate({ item, next: item.quantity - 1 })}
                      aria-label="Diminuer la quantite"
                    >
                      −
                    </button>
                    <span>{item.quantity}</span>
                    <button
                      type="button"
                      disabled={qtyMutation.isPending}
                      onClick={() => qtyMutation.mutate({ item, next: item.quantity + 1 })}
                      aria-label="Augmenter la quantite"
                    >
                      +
                    </button>
                  </div>

                  <div style={{ minWidth: 96, textAlign: 'right' }}>
                    <Price value={item.subtotal} />
                  </div>

                  <button
                    type="button"
                    className="btn secondary mp-btn-sm"
                    disabled={qtyMutation.isPending}
                    onClick={() => qtyMutation.mutate({ item, next: 0 })}
                    aria-label={`Supprimer ${item.productName}`}
                  >
                    <Trash2 size={15} />
                  </button>
                </div>
              </div>
            ))}
          </section>

          <section className="panel" style={{ margin: 0 }}>
            <h2 style={{ marginTop: 0 }}>Validation de commande</h2>
            <div className="mp-summary-row">
              <span>Sous-total</span>
              <Price value={cart.data.total} />
            </div>
            <div className="mp-summary-row mp-summary-total">
              <span>Total a payer</span>
              <Price value={cart.data.total} />
            </div>

            <form onSubmit={handleCheckout} style={{ display: 'grid', gap: 14, marginTop: 16 }}>
              <Field label="Adresse de livraison" required error={addressError}>
                <input
                  value={shippingAddress}
                  onChange={(e) => setShippingAddress(e.target.value)}
                  placeholder="Ex: 14 Avenue Habib Bourguiba, Tunis"
                />
              </Field>

              <div className="form-field">
                <span>Mode de paiement</span>
                <div className="mp-pay-methods">
                  <button
                    type="button"
                    className={`mp-pay-card ${paymentMethod === 'CARD_TEST' ? 'selected' : ''}`}
                    onClick={() => setPaymentMethod('CARD_TEST')}
                  >
                    <CreditCard size={18} color="var(--orange)" />
                    <strong>Carte simulee</strong>
                    <span>Validation immediate</span>
                  </button>
                  <button
                    type="button"
                    className={`mp-pay-card ${paymentMethod === 'CASH_ON_DELIVERY' ? 'selected' : ''}`}
                    onClick={() => setPaymentMethod('CASH_ON_DELIVERY')}
                  >
                    <Truck size={18} color="var(--orange)" />
                    <strong>A la livraison</strong>
                    <span>Especes a reception</span>
                  </button>
                </div>
              </div>

              <button type="submit" className="btn primary" disabled={checkoutMutation.isPending}>
                <CreditCard size={16} style={{ marginRight: 8 }} />
                {checkoutMutation.isPending ? 'Validation en cours...' : 'Confirmer la commande'}
              </button>
            </form>
          </section>
        </div>
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </Guard>
  );
}
