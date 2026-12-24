import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CreditCard, PackageCheck, Ticket, XCircle } from 'lucide-react';
import { marketplaceApi, type Coupon, type Order, type OrderItem } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { ConfirmDialog, Modal, Toast } from '../../components/ui';
import { apiMessage, when } from './logic';
import { Empty, Guard, MpStatus, Price } from './parts';

export function OrdersPage() {
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [payingOrder, setPayingOrder] = useState<Order | null>(null);
  const [cancellingId, setCancellingId] = useState<number | null>(null);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const allowed = auth.authenticated && auth.hasRole('BUYER', 'SELLER');

  const orders = useQuery({
    queryKey: ['mp-orders', auth.userId],
    queryFn: () => marketplaceApi.myOrders(auth.userId!),
    enabled: allowed && Boolean(auth.userId),
  });

  const coupons = useQuery({
    queryKey: ['mp-my-coupons', auth.userId],
    queryFn: () => marketplaceApi.myCoupons(auth.userId!),
    enabled: allowed && Boolean(auth.userId),
  });

  const payMutation = useMutation({
    mutationFn: (orderId: number) => marketplaceApi.pay(orderId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-orders', auth.userId] });
      setPayingOrder(null);
      setToast({ message: 'Paiement simule valide avec succes.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const cancelMutation = useMutation({
    mutationFn: (orderId: number) => marketplaceApi.cancelOrder(orderId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-orders', auth.userId] });
      setCancellingId(null);
      setToast({ message: 'Commande annulee.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  return (
    <Guard
      allowed={allowed}
      title="Historique des commandes"
      text={
        auth.authenticated
          ? 'Votre role actuel ne permet pas de consulter les commandes personnelles.'
          : 'Connectez-vous pour suivre vos commandes et paiements.'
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
          <h1>Mes commandes</h1>
          <p>Consultez votre historique, reglez une commande ou suivez votre colis.</p>
        </div>
        <Link className="btn secondary" to="/boutique">
          Retour a la boutique
        </Link>
      </header>

      {orders.isLoading && <div className="panel loading">Chargement de vos commandes...</div>}
      {orders.isError && (
        <div className="panel error" role="alert">
          <h2>Erreur de chargement</h2>
          <p>{apiMessage(orders.error)}</p>
          <button type="button" className="btn secondary" onClick={() => orders.refetch()}>
            Reessayer
          </button>
        </div>
      )}

      {orders.isSuccess && orders.data.length === 0 && (
        <Empty
          title="Aucune commande"
          text="Vous n'avez pas encore passe de commande sur la Marketplace."
          action={
            <Link className="btn primary" to="/boutique">
              Decouvrir les produits
            </Link>
          }
        />
      )}

      {orders.isSuccess && orders.data.length > 0 && (
        <div style={{ display: 'grid', gap: 16 }}>
          {(orders.data as Order[]).map((order: Order) => {
            const canPay =
              order.paymentStatus !== 'SUCCESS' &&
              order.status !== 'CANCELLED' &&
              order.status !== 'REFUNDED';
            const canCancel = order.status === 'PENDING' || order.status === 'PAID';
            return (
              <article key={order.id} className="panel" style={{ margin: 0 }}>
                <div className="card-heading" style={{ flexWrap: 'wrap' }}>
                  <div>
                    <h2 style={{ margin: '0 0 4px' }}>Commande #{order.id}</h2>
                    <span className="muted" style={{ fontSize: 13 }}>
                      Passee le {when(order.createdAt)} · Adresse : {order.shippingAddress}
                    </span>
                  </div>
                  <div className="mp-card-actions">
                    <MpStatus value={order.status} />
                    {order.paymentStatus && <MpStatus value={order.paymentStatus} />}
                  </div>
                </div>

                <div className="mp-table-wrap" style={{ margin: '14px 0', boxShadow: 'none' }}>
                  <table className="mp-table">
                    <thead>
                      <tr>
                        <th>Produit</th>
                        <th>Quantite</th>
                        <th>Prix unitaire</th>
                        <th>Sous-total</th>
                      </tr>
                    </thead>
                    <tbody>
                      {order.items.map((item: OrderItem, idx: number) => (
                        <tr key={`${order.id}-${item.productId}-${idx}`}>
                          <td>{item.productName}</td>
                          <td>{item.quantity}</td>
                          <td>
                            <Price value={item.unitPrice} />
                          </td>
                          <td>
                            <Price value={item.subtotal} />
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="card-heading" style={{ flexWrap: 'wrap' }}>
                  <div style={{ display: 'flex', gap: 14, alignItems: 'center', flexWrap: 'wrap' }}>
                    <span>
                      Total : <Price value={order.totalAmount} />
                    </span>
                    {Number(order.discountAmount) > 0 && (
                      <span className="muted" style={{ fontSize: 13 }}>
                        (Remise : <Price value={order.discountAmount} />)
                      </span>
                    )}
                  </div>

                  <div className="mp-card-actions">
                    {order.trackingNumber && (
                      <Link
                        className="btn secondary mp-btn-sm"
                        to={`/boutique/livraison/${encodeURIComponent(order.trackingNumber)}`}
                      >
                        <PackageCheck size={15} style={{ marginRight: 5 }} />
                        Suivre ({order.trackingNumber})
                      </Link>
                    )}
                    {canPay && (
                      <button
                        type="button"
                        className="btn primary mp-btn-sm"
                        onClick={() => setPayingOrder(order)}
                      >
                        <CreditCard size={15} style={{ marginRight: 5 }} />
                        Payer (carte simulee)
                      </button>
                    )}
                    {canCancel && (
                      <button
                        type="button"
                        className="btn secondary mp-btn-sm"
                        onClick={() => setCancellingId(order.id)}
                      >
                        <XCircle size={15} style={{ marginRight: 5 }} />
                        Annuler
                      </button>
                    )}
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}

      {coupons.isSuccess && coupons.data.length > 0 && (
        <section className="panel" style={{ marginTop: 22 }}>
          <div className="card-heading">
            <h2 style={{ margin: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
              <Ticket size={20} color="var(--orange)" />
              Mes coupons de reduction
            </h2>
          </div>
          <div className="mp-table-wrap" style={{ marginTop: 14, boxShadow: 'none' }}>
            <table className="mp-table">
              <thead>
                <tr>
                  <th>Code</th>
                  <th>Reduction</th>
                  <th>Statut</th>
                  <th>Expiration</th>
                </tr>
              </thead>
              <tbody>
                {(coupons.data as Coupon[]).map((coupon: Coupon) => (
                  <tr key={coupon.id}>
                    <td>
                      <strong>{coupon.code}</strong>
                    </td>
                    <td>{coupon.discountPercent}%</td>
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
        </section>
      )}

      {payingOrder && (
        <Modal title={`Paiement securise · Commande #${payingOrder.id}`} onClose={() => setPayingOrder(null)}>
          <div style={{ display: 'grid', gap: 14 }}>
            <div className="mp-alert">
              <span>Simulation de paiement par carte bancaire (environnement de test PAWRADISE).</span>
            </div>
            <p style={{ margin: 0 }}>
              Montant a regler : <Price value={payingOrder.totalAmount} />
            </p>
            <div className="dialog-actions" style={{ padding: 0 }}>
              <button type="button" className="btn secondary" onClick={() => setPayingOrder(null)}>
                Fermer
              </button>
              <button
                type="button"
                className="btn primary"
                disabled={payMutation.isPending}
                onClick={() => payMutation.mutate(payingOrder.id)}
              >
                {payMutation.isPending ? 'Traitement...' : 'Valider le paiement'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {cancellingId !== null && (
        <ConfirmDialog
          title="Annuler la commande"
          message={`Voulez-vous vraiment annuler la commande #${cancellingId} ?`}
          confirmLabel="Annuler la commande"
          onCancel={() => setCancellingId(null)}
          onConfirm={() => cancelMutation.mutate(cancellingId)}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </Guard>
  );
}
