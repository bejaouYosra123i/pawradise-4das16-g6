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
      if (!submitted) throw new Error('Aucune recherche');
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
      title="Suivi de livraison"
      text="Connectez-vous pour consulter le suivi de vos livraisons."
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
          <span className="eyebrow">Logistique PAWRADISE</span>
          <h1>Suivi des livraisons</h1>
          <p>Recherchez un colis par numero de suivi ou numero de commande.</p>
        </div>
      </header>

      <form className="mp-filters" style={{ gridTemplateColumns: '1fr 2fr auto' }} onSubmit={handleSubmit}>
        <label>
          Type de recherche
          <select value={mode} onChange={(e) => setMode(e.target.value as 'tracking' | 'order')}>
            <option value="tracking">Numero de suivi</option>
            <option value="order">Numero de commande</option>
          </select>
        </label>
        <label>
          {mode === 'tracking' ? 'Numero de suivi' : 'ID de commande'}
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder={mode === 'tracking' ? 'Ex: TRK-...' : 'Ex: 12'}
          />
        </label>
        <button type="submit" className="btn primary">
          <Search size={16} style={{ marginRight: 6 }} />
          Rechercher
        </button>
      </form>

      {!submitted && (
        <Empty
          title="Entrez un numero de suivi"
          text="Vous pouvez retrouver votre numero de suivi depuis la page Mes commandes."
        />
      )}

      {delivery.isLoading && <div className="panel loading">Recherche de la livraison...</div>}
      {delivery.isError && (
        <div className="panel error" role="alert">
          <h2>Livraison introuvable ou non autorisee</h2>
          <p>{apiMessage(delivery.error)}</p>
        </div>
      )}

      {delivery.isSuccess && d && (
        <section className="panel">
          <div className="card-heading" style={{ flexWrap: 'wrap' }}>
            <div>
              <h2 style={{ margin: '0 0 4px' }}>Colis {d.trackingNumber}</h2>
              <span className="muted">Commande #{d.orderId} · Adresse : {d.address}</span>
            </div>
            <div className="mp-card-actions">
              <MpStatus value={d.priority} />
              <MpStatus value={d.status} />
            </div>
          </div>

          {d.status === 'RETURNED' ? (
            <div className="mp-alert danger" style={{ marginTop: 18 }}>
              <span>Ce colis a ete retourne a l'expediteur.</span>
            </div>
          ) : (
            <div className="mp-steps">
              <div className={`mp-step ${stepIndex >= 1 ? 'done' : ''}`}>
                <Package size={18} />
                <span>1. En preparation</span>
              </div>
              <div className={`mp-step ${stepIndex >= 2 ? 'done' : ''}`}>
                <Truck size={18} />
                <span>2. Expediee</span>
              </div>
              <div className={`mp-step ${stepIndex >= 3 ? 'done' : ''}`}>
                <CheckCircle2 size={18} />
                <span>3. Livree</span>
              </div>
            </div>
          )}
        </section>
      )}
    </Guard>
  );
}
