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
      setToast({ message: 'Simulated payment confirmed successfully.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const cancelMutation = useMutation({
    mutationFn: (orderId: number) => marketplaceApi.cancelOrder(orderId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-orders', auth.userId] });
      setCancellingId(null);
      setToast({ message: 'Order cancelled.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  return (
    <Guard
      allowed={allowed}
      title="Order history"
      text={
        auth.authenticated
          ? 'Your current role cannot view personal orders.'
          : 'Sign in to track your orders and payments.'
      }
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Sign in
          </button>
        ) : undefined
      }
    >
      <header className="module-head">
        <div>
          <span className="eyebrow">Buyer space</span>
          <h1>My orders</h1>
          <p>Review your order history, pay for an order, or track your parcel.</p>
        </div>
        <Link className="btn secondary" to="/boutique">
          Back to shop
        </Link>
      </header>

      {orders.isLoading && <div className="panel loading">Loading your orders...</div>}
      {orders.isError && (
        <div className="panel error" role="alert">
          <h2>Loading error</h2>
          <p>{apiMessage(orders.error)}</p>
          <button type="button" className="btn secondary" onClick={() => orders.refetch()}>
            Retry
          </button>
        </div>
      )}

      {orders.isSuccess && orders.data.length === 0 && (
        <Empty
          title="No orders yet"
          text="You have not placed any orders on the Marketplace yet."
          action={
            <Link className="btn primary" to="/boutique">
              Browse products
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
                    <h2 style={{ margin: '0 0 4px' }}>Order #{order.id}</h2>
                    <span className="muted" style={{ fontSize: 13 }}>
                      Placed on {when(order.createdAt)} · Address: {order.shippingAddress}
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
                        <th>Product</th>
                        <th>Quantity</th>
                        <th>Unit price</th>
                        <th>Subtotal</th>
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
                      Total: <Price value={order.totalAmount} />
                    </span>
                    {Number(order.discountAmount) > 0 && (
                      <span className="muted" style={{ fontSize: 13 }}>
                        (Discount: <Price value={order.discountAmount} />)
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
                        Track ({order.trackingNumber})
                      </Link>
                    )}
                    {canPay && (
                      <button
                        type="button"
                        className="btn primary mp-btn-sm"
                        onClick={() => setPayingOrder(order)}
                      >
                        <CreditCard size={15} style={{ marginRight: 5 }} />
                        Pay (test card)
                      </button>
                    )}
                    {canCancel && (
                      <button
                        type="button"
                        className="btn secondary mp-btn-sm"
                        onClick={() => setCancellingId(order.id)}
                      >
                        <XCircle size={15} style={{ marginRight: 5 }} />
                        Cancel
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
              My discount coupons
            </h2>
          </div>
          <div className="mp-table-wrap" style={{ marginTop: 14, boxShadow: 'none' }}>
            <table className="mp-table">
              <thead>
                <tr>
                  <th>Code</th>
                  <th>Discount</th>
                  <th>Status</th>
                  <th>Expires</th>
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
                        {coupon.used ? 'Used' : 'Available'}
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
        <Modal title={`Secure payment · Order #${payingOrder.id}`} onClose={() => setPayingOrder(null)}>
          <div style={{ display: 'grid', gap: 14 }}>
            <div className="mp-alert">
              <span>Simulated card payment (PAWRADISE test environment).</span>
            </div>
            <p style={{ margin: 0 }}>
              Amount due: <Price value={payingOrder.totalAmount} />
            </p>
            <div className="dialog-actions" style={{ padding: 0 }}>
              <button type="button" className="btn secondary" onClick={() => setPayingOrder(null)}>
                Close
              </button>
              <button
                type="button"
                className="btn primary"
                disabled={payMutation.isPending}
                onClick={() => payMutation.mutate(payingOrder.id)}
              >
                {payMutation.isPending ? 'Processing...' : 'Confirm payment'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {cancellingId !== null && (
        <ConfirmDialog
          title="Cancel order"
          message={`Are you sure you want to cancel order #${cancellingId}?`}
          confirmLabel="Cancel order"
          onCancel={() => setCancellingId(null)}
          onConfirm={() => cancelMutation.mutate(cancellingId)}
        />
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </Guard>
  );
}
