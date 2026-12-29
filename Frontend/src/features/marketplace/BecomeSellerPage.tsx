import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Store } from 'lucide-react';
import { ApiError } from '../../api/http';
import { marketplaceApi } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Field, Toast } from '../../components/ui';
import { apiMessage } from './logic';
import { Guard, MpStatus } from './parts';

export function BecomeSellerPage() {
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [shopName, setShopName] = useState('');
  const [email, setEmail] = useState(auth.email ?? '');
  const [errors, setErrors] = useState<{ shopName?: string; email?: string }>({});
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const allowed = auth.authenticated;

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

  const createMutation = useMutation({
    mutationFn: () => marketplaceApi.createShop({ shopName: shopName.trim(), email: email.trim() }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-my-shop', auth.userId] });
      setToast({ message: 'Shop application submitted. Pending approval.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    const nextErrors: { shopName?: string; email?: string } = {};
    if (!shopName.trim()) nextErrors.shopName = 'Shop name is required.';
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      nextErrors.email = 'A valid email address is required.';
    }
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;
    createMutation.mutate();
  };

  return (
    <Guard
      allowed={allowed}
      title="Open a shop"
      text="Sign in to submit a shop application or check its status."
      action={
        <button type="button" className="btn primary" onClick={auth.login}>
          Sign in
        </button>
      }
    >
      <header className="module-head">
        <div>
          <span className="eyebrow">PAWRADISE Partner</span>
          <h1>Become a seller</h1>
          <p>Create your shop on the Marketplace and track approval by the PAWRADISE team.</p>
        </div>
      </header>

      {myShop.isLoading && <div className="panel loading">Checking your shop...</div>}

      {myShop.isError && (
        <div className="panel error" role="alert">
          <h2>Unable to verify your shop</h2>
          <p>{apiMessage(myShop.error)}</p>
        </div>
      )}

      {myShop.isSuccess && myShop.data && (
        <section className="panel">
          <div className="card-heading" style={{ flexWrap: 'wrap' }}>
            <div>
              <span className="eyebrow">Application status</span>
              <h2 style={{ margin: '6px 0 4px' }}>{myShop.data.shopName}</h2>
              <p className="muted" style={{ margin: 0 }}>{myShop.data.email}</p>
            </div>
            <MpStatus value={myShop.data.status} />
          </div>

          <div
            className={`mp-alert ${
              myShop.data.status === 'ACTIVE' ? 'ok' : myShop.data.status === 'SUSPENDED' ? 'danger' : 'warn'
            }`}
            style={{ marginTop: 18 }}
          >
            <span>
              {myShop.data.status === 'PENDING' &&
                'Your shop is awaiting activation by an administrator.'}
              {myShop.data.status === 'ACTIVE' &&
                'Your shop is active! You can now manage your products and track sales.'}
              {myShop.data.status === 'SUSPENDED' &&
                'Your shop is currently suspended. Please contact PAWRADISE administration.'}
            </span>
            {auth.hasRole('SELLER') && (
              <Link className="btn primary mp-btn-sm" to="/boutique/vendeur">
                Go to seller dashboard
              </Link>
            )}
          </div>
        </section>
      )}

      {myShop.isSuccess && myShop.data === null && (
        <section className="panel" style={{ maxWidth: 620 }}>
          <h2 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
            <Store size={20} color="var(--orange)" />
            New shop application
          </h2>
          <form onSubmit={handleSubmit} style={{ display: 'grid', gap: 15 }}>
            <Field label="Shop name" required error={errors.shopName}>
              <input
                value={shopName}
                onChange={(e) => setShopName(e.target.value)}
                placeholder="e.g. PawCare Tunis"
              />
            </Field>
            <Field label="Business email" required error={errors.email}>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="contact@myshop.tn"
              />
            </Field>
            <button type="submit" className="btn primary" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Submitting...' : 'Submit application'}
            </button>
          </form>
        </section>
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </Guard>
  );
}
