import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CheckCircle2, Package, Search, Truck } from 'lucide-react';
import { marketplaceApi } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { apiMessage } from './logic';
import { Empty, Guard, MpStatus } from './parts';

export function DeliveryTrackingPage() {
  const { trackingNumber: paramTracking } = useParams();
  const auth = useAuth();
  const [mode, setMode] = useState<'tracking' | 'order'>('tracking');
  const [input, setInput] = useState(paramTracking ?? '');
  const [submitted, setSubmitted] = useState<{ mode: 'tracking' | 'order'; value: string } | null>(
    paramTracking ? { mode: 'tracking', value: paramTracking } : null,
  );

  const allowed = auth.authenticated && auth.hasRole('BUYER', 'SELLER', 'ADMIN');

  const delivery = useQuery({
    queryKey: ['mp-delivery', submitted?.mode, submitted?.value],
    queryFn: () => {
      if (!submitted) throw new Error('No query provided');
      if (submitted.mode === 'order') return marketplaceApi.deliveryByOrder(Number(submitted.value));
      return marketplaceApi.deliveryByTracking(submitted.value);
    },
    enabled: allowed && Boolean(submitted?.value),
  });

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    const trimmed = input.trim();
    if (!trimmed) return;
    setSubmitted({ mode, value: trimmed });
  };

  const d = delivery.data;
  const stepIndex = d?.status === 'DELIVERED' ? 3 : d?.status === 'SHIPPED' ? 2 : d?.status === 'PREPARING' ? 1 : 0;

  return (
    <Guard
      allowed={allowed}
      title="Delivery tracking"
      text="Sign in to track your deliveries."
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
          <span className="eyebrow">PAWRADISE Logistics</span>
          <h1>Delivery tracking</h1>
          <p>Look up a parcel by tracking number or order ID.</p>
        </div>
      </header>

      <form className="mp-filters" style={{ gridTemplateColumns: '1fr 2fr auto' }} onSubmit={handleSubmit}>
        <label>
          Search by
          <select value={mode} onChange={(e) => setMode(e.target.value as 'tracking' | 'order')}>
            <option value="tracking">Tracking number</option>
            <option value="order">Order ID</option>
          </select>
        </label>
        <label>
          {mode === 'tracking' ? 'Tracking number' : 'Order ID'}
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder={mode === 'tracking' ? 'e.g. TRK-...' : 'e.g. 12'}
          />
        </label>
        <button type="submit" className="btn primary">
          <Search size={16} style={{ marginRight: 6 }} />
          Track
        </button>
      </form>

      {!submitted && (
        <Empty
          title="Enter a tracking number"
          text="You can find your tracking number on the My orders page."
        />
      )}

      {delivery.isLoading && <div className="panel loading">Looking up delivery...</div>}
      {delivery.isError && (
        <div className="panel error" role="alert">
          <h2>Delivery not found or unauthorized</h2>
          <p>{apiMessage(delivery.error)}</p>
        </div>
      )}

      {delivery.isSuccess && d && (
        <section className="panel">
          <div className="card-heading" style={{ flexWrap: 'wrap' }}>
            <div>
              <h2 style={{ margin: '0 0 4px' }}>Parcel {d.trackingNumber}</h2>
              <span className="muted">Order #{d.orderId} · Address: {d.address}</span>
            </div>
            <div className="mp-card-actions">
              <MpStatus value={d.priority} />
              <MpStatus value={d.status} />
            </div>
          </div>

          {d.status === 'RETURNED' ? (
            <div className="mp-alert danger" style={{ marginTop: 18 }}>
              <span>This parcel was returned to the sender.</span>
            </div>
          ) : (
            <div className="mp-steps">
              <div className={`mp-step ${stepIndex >= 1 ? 'done' : ''}`}>
                <Package size={18} />
                <span>1. Preparing</span>
              </div>
              <div className={`mp-step ${stepIndex >= 2 ? 'done' : ''}`}>
                <Truck size={18} />
                <span>2. Shipped</span>
              </div>
              <div className={`mp-step ${stepIndex >= 3 ? 'done' : ''}`}>
                <CheckCircle2 size={18} />
                <span>3. Delivered</span>
              </div>
            </div>
          )}
        </section>
      )}
    </Guard>
  );
}
