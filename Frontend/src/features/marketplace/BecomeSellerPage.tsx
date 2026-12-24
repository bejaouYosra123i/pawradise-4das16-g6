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
      setToast({ message: 'Demande de boutique envoyee. En attente de validation.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    const nextErrors: { shopName?: string; email?: string } = {};
    if (!shopName.trim()) nextErrors.shopName = 'Nom de boutique obligatoire.';
    if (!email.trim() || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
      nextErrors.email = 'Adresse email valide obligatoire.';
    }
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) return;
    createMutation.mutate();
  };

  return (
    <Guard
      allowed={allowed}
      title="Ouvrir une boutique"
      text="Connectez-vous pour soumettre une demande de boutique ou suivre son statut."
      action={
        <button type="button" className="btn primary" onClick={auth.login}>
          Connexion
        </button>
      }
    >
      <header className="module-head">
        <div>
          <span className="eyebrow">Partenaire PAWRADISE</span>
          <h1>Devenir vendeur</h1>
          <p>Creez votre boutique sur la Marketplace et suivez sa validation par l'equipe PAWRADISE.</p>
        </div>
      </header>

      {myShop.isLoading && <div className="panel loading">Verification de votre boutique...</div>}

      {myShop.isError && (
        <div className="panel error" role="alert">
          <h2>Impossible de verifier votre boutique</h2>
          <p>{apiMessage(myShop.error)}</p>
        </div>
      )}

      {myShop.isSuccess && myShop.data && (
        <section className="panel">
          <div className="card-heading" style={{ flexWrap: 'wrap' }}>
            <div>
              <span className="eyebrow">Statut de votre demande</span>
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
                "Votre boutique est en attente d'activation par un administrateur."}
              {myShop.data.status === 'ACTIVE' &&
                'Votre boutique est active ! Vous pouvez gerer vos produits et suivre vos ventes.'}
              {myShop.data.status === 'SUSPENDED' &&
                "Votre boutique est actuellement suspendue. Contactez l'administration PAWRADISE."}
            </span>
            {auth.hasRole('SELLER') && (
              <Link className="btn primary mp-btn-sm" to="/boutique/vendeur">
                Acceder a l'espace vendeur
              </Link>
            )}
          </div>
        </section>
      )}

      {myShop.isSuccess && myShop.data === null && (
        <section className="panel" style={{ maxWidth: 620 }}>
          <h2 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
            <Store size={20} color="var(--orange)" />
            Nouvelle demande de boutique
          </h2>
          <form onSubmit={handleSubmit} style={{ display: 'grid', gap: 15 }}>
            <Field label="Nom de la boutique" required error={errors.shopName}>
              <input
                value={shopName}
                onChange={(e) => setShopName(e.target.value)}
                placeholder="Ex: PawCare Tunis"
              />
            </Field>
            <Field label="Email professionnel" required error={errors.email}>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="contact@maboutique.tn"
              />
            </Field>
            <button type="submit" className="btn primary" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Envoi en cours...' : 'Envoyer la demande'}
            </button>
          </form>
        </section>
      )}

      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </Guard>
  );
}
