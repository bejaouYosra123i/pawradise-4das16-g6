import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RotateCcw, ShoppingBag, Sparkles, Store } from 'lucide-react';
import { marketplaceApi, type Category, type Product } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Toast } from '../../components/ui';
import { apiMessage } from './logic';
import { animals, labelOf } from './labels';
import { Empty, Price, SkeletonGrid } from './parts';

type SortKey = 'default' | 'price-asc' | 'price-desc' | 'available';

export function Catalog() {
  const auth = useAuth();
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [animal, setAnimal] = useState('');
  const [sort, setSort] = useState<SortKey>('default');
  const [draft, setDraft] = useState('');
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  const categories = useQuery({ queryKey: ['mp-categories'], queryFn: marketplaceApi.categories });
  const products = useQuery({
    queryKey: ['mp-products', search, categoryId, animal],
    queryFn: () =>
      marketplaceApi.products({
        search,
        categoryId: categoryId ? Number(categoryId) : undefined,
        targetAnimal: animal || undefined,
      }),
  });

  const addMutation = useMutation({
    mutationFn: (productId: number) => {
      if (!auth.userId) throw new Error('Connexion requise');
      return marketplaceApi.addCartItem(auth.userId, { productId, quantity: 1 });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      setToast({ message: 'Produit ajoute au panier.', kind: 'success' });
    },
    onError: (err: unknown) => {
      setToast({ message: apiMessage(err), kind: 'error' });
    },
  });

  const rawList: Product[] = products.data ?? [];
  const list = useMemo(() => {
    const copy = [...rawList];
    if (sort === 'price-asc') copy.sort((a, b) => Number(a.price) - Number(b.price));
    else if (sort === 'price-desc') copy.sort((a, b) => Number(b.price) - Number(a.price));
    else if (sort === 'available') copy.sort((a, b) => Number(b.available) - Number(a.available));
    return copy;
  }, [rawList, sort]);

  const counts = useMemo(
    () => ({
      available: rawList.filter((item: Product) => item.available).length,
      shops: new Set(rawList.map((item: Product) => item.sellerId)).size,
    }),
    [rawList],
  );
  const hasFilters = Boolean(search || categoryId || animal || sort !== 'default');
  const categoryList = (categories.data ?? []) as Category[];

  const resetFilters = () => {
    setDraft('');
    setSearch('');
    setCategoryId('');
    setAnimal('');
    setSort('default');
  };

  return (
    <div>
      <section className="mp-hero">
        <div>
          <span className="mp-hero-eyebrow">
            <Sparkles size={14} />
            PAWRADISE · Marketplace Officielle
          </span>
          <h1>Tout pour le bien-etre de vos compagnons.</h1>
          <p>
            Commandez aupres des boutiques verifiees PAWRADISE : alimentation, accessoires et soins livres partout en
            Tunisie, avec suivi en temps reel.
          </p>
          <div className="actions">
            {auth.authenticated ? (
              <Link className="btn primary" to="/boutique/devenir-vendeur">
                <Store size={16} style={{ marginRight: 7 }} />
                {auth.hasRole('SELLER') ? 'Gerer ma boutique' : 'Ouvrir une boutique'}
              </Link>
            ) : (
              <button className="btn primary" type="button" onClick={auth.login}>
                Se connecter pour commander
              </button>
            )}
            <a className="btn secondary" href="#mp-catalogue">
              Explorer les produits
            </a>
          </div>
        </div>

        <div className="mp-hero-stats">
          <div className="mp-hero-stat">
            <strong>{rawList.length}</strong>
            <span>Produits references</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{counts.available}</strong>
            <span>En stock immediat</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{categoryList.length}</strong>
            <span>Categories actives</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{counts.shops}</strong>
            <span>Boutique(s) partenaire(s)</span>
          </div>
        </div>
      </section>

      <div id="mp-catalogue" className="mp-chip-bar" aria-label="Filtres rapides par categorie">
        <button
          type="button"
          className={`mp-chip ${categoryId === '' ? 'active' : ''}`}
          onClick={() => setCategoryId('')}
        >
          Tout le catalogue
        </button>
        {categoryList.map((cat) => (
          <button
            key={cat.id}
            type="button"
            className={`mp-chip ${categoryId === String(cat.id) ? 'active' : ''}`}
            onClick={() => setCategoryId(String(cat.id))}
          >
            {cat.name}
          </button>
        ))}
      </div>

      <form
        className="mp-filters"
        onSubmit={(event) => {
          event.preventDefault();
          setSearch(draft.trim());
        }}
      >
        <label>
          Recherche
          <input
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            placeholder="Croquettes, laisse, jouet..."
          />
        </label>
        <label>
          Categorie
          <select value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
            <option value="">Toutes</option>
            {categoryList.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Animal
          <select value={animal} onChange={(event) => setAnimal(event.target.value)}>
            <option value="">Tous</option>
            {animals.map((item) => (
              <option key={item.id} value={item.id}>
                {item.label}
              </option>
            ))}
          </select>
        </label>
        <label>
          Trier par
          <select value={sort} onChange={(event) => setSort(event.target.value as SortKey)}>
            <option value="default">Pertinence</option>
            <option value="price-asc">Prix croissant</option>
            <option value="price-desc">Prix decroissant</option>
            <option value="available">Disponibles d'abord</option>
          </select>
        </label>
        <div className="mp-card-actions">
          <button className="btn primary mp-btn-sm" type="submit">
            Filtrer
          </button>
          {hasFilters && (
            <button className="btn secondary mp-btn-sm" type="button" onClick={resetFilters} title="Reinitialiser">
              <RotateCcw size={15} />
            </button>
          )}
        </div>
      </form>

      {products.isLoading && <SkeletonGrid />}
      {products.isError && (
        <div className="panel error" role="alert">
          <h2>Catalogue indisponible</h2>
          <p>{apiMessage(products.error)}</p>
          <button className="btn secondary" type="button" onClick={() => products.refetch()}>
            Reessayer
          </button>
        </div>
      )}
      {products.isSuccess && list.length === 0 && (
        <Empty
          title="Aucun produit"
          text="Aucun article ne correspond a ces filtres dans la base Marketplace."
          action={
            hasFilters ? (
              <button type="button" className="btn secondary" onClick={resetFilters}>
                Voir tout le catalogue
              </button>
            ) : undefined
          }
        />
      )}
      {products.isSuccess && list.length > 0 && (
        <>
          <p className="muted" style={{ fontSize: 13.5 }}>
            {list.length} produit(s) affiche(s), dont {counts.available} disponible(s)
          </p>
          <div className="mp-grid">
            {list.map((product) => (
              <ProductCard
                key={product.id}
                product={product}
                canBuy={auth.authenticated && auth.hasRole('BUYER', 'SELLER')}
                adding={addMutation.isPending && addMutation.variables === product.id}
                onAdd={() => addMutation.mutate(product.id)}
              />
            ))}
          </div>
        </>
      )}
      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </div>
  );
}

function ProductCard({
  product,
  canBuy,
  adding,
  onAdd,
}: {
  product: Product;
  canBuy: boolean;
  adding: boolean;
  onAdd: () => void;
}) {
  const stockClass = !product.available ? 'off' : product.lowStock ? 'low' : 'ok';
  const stockText = !product.available
    ? 'Rupture'
    : product.lowStock
      ? `Plus que ${product.stockQuantity}`
      : 'En stock';

  return (
    <article className="mp-card">
      <Link to={`/boutique/produit/${product.id}`} className="mp-photo">
        {product.imageUrl ? <img src={product.imageUrl} alt={product.name} /> : <span aria-hidden="true">🐾</span>}
        {product.targetAnimal && <span className="mp-animal-chip">{labelOf(product.targetAnimal)}</span>}
        <span className={`mp-stock-pill ${stockClass}`}>{stockText}</span>
      </Link>
      <div className="mp-card-body">
        <span className="mp-card-category">{product.categoryName || 'Catalogue'}</span>
        <h2>
          <Link to={`/boutique/produit/${product.id}`}>{product.name}</Link>
        </h2>
        <div className="mp-shop-line">
          <Store size={13} color="var(--orange)" />
          <span>{product.shopName || 'Boutique PAWRADISE'}</span>
        </div>
        <div className="mp-card-footer">
          <Price value={product.price} />
          <div className="mp-card-actions">
            {canBuy && product.available && (
              <button
                type="button"
                className="btn primary mp-btn-sm"
                disabled={adding}
                onClick={onAdd}
                aria-label={`Ajouter ${product.name} au panier`}
              >
                <ShoppingBag size={14} style={{ marginRight: 5 }} />
                {adding ? '...' : 'Ajouter'}
              </button>
            )}
            <Link className="btn secondary mp-btn-sm" to={`/boutique/produit/${product.id}`}>
              Details
            </Link>
          </div>
        </div>
      </div>
    </article>
  );
}
