import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, CheckCircle2, HeartPulse, ShoppingBag, Sparkles, Store } from 'lucide-react';
import { marketplaceApi, type ProductRecommendation } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Toast } from '../../components/ui';
import { animals, labelOf } from './labels';
import { apiMessage } from './logic';
import { Empty, Guard, Price, ProductImage } from './parts';

export function RecommendationsPage() {
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [animalInput, setAnimalInput] = useState('1');
  const [speciesInput, setSpeciesInput] = useState('DOG');
  const [submitted, setSubmitted] = useState<{ animalId: number; targetAnimal: string }>({
    animalId: 1,
    targetAnimal: 'DOG',
  });
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const canAccess = auth.authenticated && auth.hasRole('BUYER', 'SELLER', 'ADMIN');
  const canBuy = auth.authenticated && auth.hasRole('BUYER', 'SELLER');

  const query = useQuery({
    queryKey: ['mp-recommendations', submitted.animalId, submitted.targetAnimal],
    queryFn: () => marketplaceApi.recommendations(submitted.animalId, submitted.targetAnimal || undefined),
    enabled: canAccess && submitted.animalId > 0,
  });

  const addMutation = useMutation({
    mutationFn: (productId: number) => {
      if (!auth.userId) throw new Error('Sign-in required');
      return marketplaceApi.addCartItem(auth.userId, { productId, quantity: 1 });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      setToast({ message: 'Recommended product added to cart.', kind: 'success' });
    },
    onError: (err: unknown) => setToast({ message: apiMessage(err), kind: 'error' }),
  });

  const onSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    const parsed = Number(animalInput.trim());
    if (!Number.isInteger(parsed) || parsed <= 0) {
      setToast({ message: 'Please enter a valid positive animal number.', kind: 'error' });
      return;
    }
    setSubmitted({ animalId: parsed, targetAnimal: speciesInput });
  };

  const data = query.data;

  return (
    <Guard
      allowed={canAccess}
      title="Personalized recommendations"
      text="Sign in with a BUYER, SELLER, or ADMIN account to fetch live product recommendations synced with Adoption and VetCare."
      action={
        !auth.authenticated ? (
          <button type="button" className="btn primary" onClick={auth.login}>
            Sign in
          </button>
        ) : undefined
      }
    >
      <div style={{ display: 'grid', gap: 18 }}>
        <section className="panel mp-rec-header">
          <div>
            <span className="mp-hero-eyebrow" style={{ background: '#fff2e8', color: 'var(--orange-dark)', borderColor: '#f5cbb0' }}>
              <Sparkles size={14} />
              Live sync · Adoption + VetCare
            </span>
            <h1 style={{ margin: '10px 0 6px' }}>Recommended for your pet</h1>
            <p className="muted" style={{ margin: 0 }}>
              Filters out allergens and prioritizes care essentials based on real-time species, allergy, and vaccination data.
            </p>
          </div>

          <form className="mp-rec-form" onSubmit={onSubmit}>
            <label>
              Animal reference
              <input
                type="number"
                min="1"
                value={animalInput}
                onChange={(e) => setAnimalInput(e.target.value)}
                aria-label="Animal reference"
              />
            </label>
            <label>
              Species
              <select value={speciesInput} onChange={(e) => setSpeciesInput(e.target.value)}>
                <option value="">Auto-detect</option>
                {animals.map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.label}
                  </option>
                ))}
              </select>
            </label>
            <button type="submit" className="btn primary" disabled={query.isFetching}>
              {query.isFetching ? 'Loading...' : 'Get recommendations'}
            </button>
          </form>
        </section>

        {query.isLoading && (
          <div className="panel loading" aria-live="polite">
            Fetching animal profile from Adoption and VetCare...
          </div>
        )}

        {query.isError && (
          <div className="panel error" role="alert">
            <h2>Recommendations unavailable</h2>
            <p>{apiMessage(query.error)}</p>
            <button type="button" className="btn secondary" onClick={() => void query.refetch()}>
              Retry
            </button>
          </div>
        )}

        {data && (
          <>
            <section className="mp-rec-summary" aria-label="Animal health profile">
              <article className="mp-rec-stat">
                <span className="mp-rec-stat-icon"><Sparkles size={18} /></span>
                <div>
                  <span className="muted">Detected species</span>
                  <strong>{data.detectedSpecies ? labelOf(data.detectedSpecies) : 'General'}</strong>
                </div>
              </article>
              <article className="mp-rec-stat">
                <span className="mp-rec-stat-icon"><AlertTriangle size={18} /></span>
                <div>
                  <span className="muted">Allergies filtered out</span>
                  <strong>{data.allergies || 'None reported'}</strong>
                </div>
              </article>
              <article className="mp-rec-stat">
                <span className="mp-rec-stat-icon">
                  {data.vaccinationUpToDate ? <CheckCircle2 size={18} /> : <HeartPulse size={18} />}
                </span>
                <div>
                  <span className="muted">Vaccination status</span>
                  <strong>
                    {data.vaccinationUpToDate
                      ? 'Up to date'
                      : `Overdue: ${data.overdueVaccines.join(', ') || 'Booster needed'}`}
                  </strong>
                </div>
              </article>
            </section>

            {data.recommendations.length === 0 ? (
              <Empty
                title="No matching products"
                text="All available catalog items were filtered out by the animal's health constraints."
              />
            ) : (
              <div className="mp-grid">
                {data.recommendations.map((rec: ProductRecommendation) => (
                  <article key={rec.product.id} className="mp-card">
                    <Link to={`/boutique/produit/${rec.product.id}`} className="mp-photo">
                      <ProductImage src={rec.product.imageUrl} alt={rec.product.name} />
                      <span className="mp-score-chip">Score {rec.score}</span>
                      {rec.product.targetAnimal && (
                        <span className="mp-animal-chip" style={{ left: 'auto', right: 10 }}>
                          {labelOf(rec.product.targetAnimal)}
                        </span>
                      )}
                    </Link>
                    <div className="mp-card-body">
                      <span className="mp-card-category">{rec.product.categoryName || 'Catalog'}</span>
                      <h2>
                        <Link to={`/boutique/produit/${rec.product.id}`}>{rec.product.name}</Link>
                      </h2>
                      <div className="mp-shop-line">
                        <Store size={13} color="var(--orange)" />
                        <span>{rec.product.shopName || 'PAWRADISE Shop'}</span>
                      </div>
                      <ul className="mp-reasons">
                        {rec.reasons.map((reason, idx) => (
                          <li key={idx}>{reason}</li>
                        ))}
                      </ul>
                      <div className="mp-card-footer">
                        <Price value={rec.product.price} />
                        <div className="mp-card-actions">
                          {canBuy && rec.product.available && (
                            <button
                              type="button"
                              className="btn primary mp-btn-sm"
                              disabled={addMutation.isPending && addMutation.variables === rec.product.id}
                              onClick={() => addMutation.mutate(rec.product.id)}
                            >
                              <ShoppingBag size={14} style={{ marginRight: 5 }} />
                              Add
                            </button>
                          )}
                          <Link className="btn secondary mp-btn-sm" to={`/boutique/produit/${rec.product.id}`}>
                            Details
                          </Link>
                        </div>
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </>
        )}

        {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
      </div>
    </Guard>
  );
}
