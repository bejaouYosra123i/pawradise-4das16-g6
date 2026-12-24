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
      if (!auth.userId) throw new Error('Sign-in required');
      return marketplaceApi.addCartItem(auth.userId, { productId, quantity: 1 });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['mp-cart', auth.userId] });
      setToast({ message: 'Product added to cart.', kind: 'success' });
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
            PAWRADISE · Official Marketplace
          </span>
          <h1>Everything for your companions' well-being.</h1>
          <p>
            Order from verified PAWRADISE shops: nutrition, accessories, and care delivered across Tunisia with
            real-time tracking.
          </p>
          <div className="actions">
            {auth.authenticated ? (
              <Link className="btn primary" to="/boutique/devenir-vendeur">
                <Store size={16} style={{ marginRight: 7 }} />
                {auth.hasRole('SELLER') ? 'Manage my shop' : 'Open a shop'}
              </Link>
            ) : (
              <button className="btn primary" type="button" onClick={auth.login}>
                Sign in to order
              </button>
            )}
            <a className="btn secondary" href="#mp-catalogue">
              Browse products
            </a>
          </div>
        </div>

        <div className="mp-hero-stats">
          <div className="mp-hero-stat">
            <strong>{rawList.length}</strong>
            <span>Listed products</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{counts.available}</strong>
            <span>In stock now</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{categoryList.length}</strong>
            <span>Active categories</span>
          </div>
          <div className="mp-hero-stat">
            <strong>{counts.shops}</strong>
            <span>Partner shop(s)</span>
          </div>
        </div>
      </section>

      <div id="mp-catalogue" className="mp-chip-bar" aria-label="Quick category filters">
        <button
          type="button"
          className={`mp-chip ${categoryId === '' ? 'active' : ''}`}
          onClick={() => setCategoryId('')}
        >
          All products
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
          Search
          <input
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            placeholder="Kibble, leash, toy..."
          />
        </label>
        <label>
          Category
          <select value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
            <option value="">All</option>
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
            <option value="">All</option>
            {animals.map((item) => (
              <option key={item.id} value={item.id}>
                {item.label}
              </option>
            ))}
          </select>
        </label>
        <label>
          Sort by
          <select value={sort} onChange={(event) => setSort(event.target.value as SortKey)}>
            <option value="default">Relevance</option>
            <option value="price-asc">Price: low to high</option>
            <option value="price-desc">Price: high to low</option>
            <option value="available">Available first</option>
          </select>
        </label>
        <div className="mp-card-actions">
          <button className="btn primary mp-btn-sm" type="submit">
            Filter
          </button>
          {hasFilters && (
            <button className="btn secondary mp-btn-sm" type="button" onClick={resetFilters} title="Reset filters">
              <RotateCcw size={15} />
            </button>
          )}
        </div>
      </form>

      {products.isLoading && <SkeletonGrid />}
      {products.isError && (
        <div className="panel error" role="alert">
          <h2>Catalog unavailable</h2>
          <p>{apiMessage(products.error)}</p>
          <button
            className="btn secondary"
            type="button"
            onClick={() => {
              void products.refetch();
              if (categories.isError) void categories.refetch();
            }}
          >
            Retry
          </button>
        </div>
      )}
      {products.isSuccess && list.length === 0 && (
        <Empty
          title="No products found"
          text="No items match these filters in the Marketplace catalog."
          action={
            hasFilters ? (
              <button type="button" className="btn secondary" onClick={resetFilters}>
                View full catalog
              </button>
            ) : undefined
          }
        />
      )}
      {products.isSuccess && list.length > 0 && (
        <>
          <p className="muted" style={{ fontSize: 13.5 }}>
            {list.length} product(s) shown, {counts.available} available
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
    ? 'Out of stock'
    : product.lowStock
      ? `Only ${product.stockQuantity} left`
      : 'In stock';

  return (
    <article className="mp-card">
      <Link to={`/boutique/produit/${product.id}`} className="mp-photo">
        {product.imageUrl ? <img src={product.imageUrl} alt={product.name} /> : <span aria-hidden="true">🐾</span>}
        {product.targetAnimal && <span className="mp-animal-chip">{labelOf(product.targetAnimal)}</span>}
        <span className={`mp-stock-pill ${stockClass}`}>{stockText}</span>
      </Link>
      <div className="mp-card-body">
        <span className="mp-card-category">{product.categoryName || 'Catalog'}</span>
        <h2>
          <Link to={`/boutique/produit/${product.id}`}>{product.name}</Link>
        </h2>
        <div className="mp-shop-line">
          <Store size={13} color="var(--orange)" />
          <span>{product.shopName || 'PAWRADISE Shop'}</span>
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
                aria-label={`Add ${product.name} to cart`}
              >
                <ShoppingBag size={14} style={{ marginRight: 5 }} />
                {adding ? '...' : 'Add'}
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
