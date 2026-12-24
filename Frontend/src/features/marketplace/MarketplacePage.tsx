import { useEffect, useState } from 'react';
import { NavLink, Route, Routes } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ClipboardList, PackageCheck, ShieldCheck, ShoppingBag, ShoppingCart, Store } from 'lucide-react';
import { marketplaceApi, type CartItem } from '../../api/marketplace';
import { useAuth } from '../../auth/AuthProvider';
import { Toast } from '../../components/ui';
import { AdminDashboard } from './AdminDashboard';
import { BecomeSellerPage } from './BecomeSellerPage';
import { CartPage } from './CartPage';
import { Catalog } from './Catalog';
import { DeliveryTrackingPage } from './DeliveryTrackingPage';
import { OrdersPage } from './OrdersPage';
import { ProductDetail } from './ProductDetail';
import { SellerDashboard } from './SellerDashboard';
import './marketplace.css';

export default function MarketplacePage() {
  const auth = useAuth();
  const [authToast, setAuthToast] = useState<string | null>(null);

  const canCart = auth.authenticated && auth.hasRole('BUYER', 'SELLER');
  const cart = useQuery({
    queryKey: ['mp-cart', auth.userId],
    queryFn: () => marketplaceApi.cart(auth.userId!),
    enabled: canCart && Boolean(auth.userId),
  });

  useEffect(() => {
    const onUnauthorized = () => setAuthToast('Session expiree ou connexion requise (401).');
    const onForbidden = () => setAuthToast('Acces refuse pour votre role (403).');
    window.addEventListener('pawradise-unauthorized', onUnauthorized);
    window.addEventListener('pawradise-forbidden', onForbidden);
    return () => {
      window.removeEventListener('pawradise-unauthorized', onUnauthorized);
      window.removeEventListener('pawradise-forbidden', onForbidden);
    };
  }, []);

  const cartCount = ((cart.data?.items ?? []) as CartItem[]).reduce((sum: number, item: CartItem) => sum + item.quantity, 0);

  return (
    <section className="mp-shell">
      <div className="mp-topbar">
        <nav className="mp-subnav" aria-label="Navigation Marketplace">
          <NavLink to="/boutique" end className={({ isActive }) => (isActive ? 'active' : '')}>
            <ShoppingBag size={16} />
            <span>Catalogue</span>
          </NavLink>

          {canCart && (
            <>
              <NavLink to="/boutique/panier" className={({ isActive }) => (isActive ? 'active' : '')}>
                <ShoppingCart size={16} />
                <span>Panier</span>
                {cartCount > 0 && <span className="mp-badge-count">{cartCount}</span>}
              </NavLink>
              <NavLink to="/boutique/commandes" className={({ isActive }) => (isActive ? 'active' : '')}>
                <ClipboardList size={16} />
                <span>Mes commandes</span>
              </NavLink>
            </>
          )}

          {auth.authenticated && (
            <>
              <NavLink to="/boutique/livraison" className={({ isActive }) => (isActive ? 'active' : '')}>
                <PackageCheck size={16} />
                <span>Livraison</span>
              </NavLink>
              <NavLink to="/boutique/devenir-vendeur" className={({ isActive }) => (isActive ? 'active' : '')}>
                <Store size={16} />
                <span>{auth.hasRole('SELLER') ? 'Statut boutique' : 'Ouvrir une boutique'}</span>
              </NavLink>
            </>
          )}

          {auth.hasRole('SELLER') && (
            <NavLink to="/boutique/vendeur" className={({ isActive }) => (isActive ? 'active' : '')}>
              <Store size={16} />
              <span>Espace vendeur</span>
            </NavLink>
          )}

          {auth.hasRole('ADMIN') && (
            <NavLink to="/boutique/admin" className={({ isActive }) => (isActive ? 'active' : '')}>
              <ShieldCheck size={16} />
              <span>Administration</span>
            </NavLink>
          )}
        </nav>

        {auth.authenticated ? (
          <div className="mp-user-pill">
            <span>{auth.name || auth.email || 'Connecte'}</span>
            {auth.roles
              .filter((r) => r === 'BUYER' || r === 'SELLER' || r === 'ADMIN')
              .map((role) => (
                <span key={role} className="mp-role-tag">
                  {role}
                </span>
              ))}
          </div>
        ) : (
          <button type="button" className="btn secondary mp-btn-sm" onClick={auth.login}>
            Se connecter
          </button>
        )}
      </div>

      <Routes>
        <Route index element={<Catalog />} />
        <Route path="produit/:id" element={<ProductDetail />} />
        <Route path="panier" element={<CartPage />} />
        <Route path="commandes" element={<OrdersPage />} />
        <Route path="livraison" element={<DeliveryTrackingPage />} />
        <Route path="livraison/:trackingNumber" element={<DeliveryTrackingPage />} />
        <Route path="devenir-vendeur" element={<BecomeSellerPage />} />
        <Route path="vendeur/*" element={<SellerDashboard />} />
        <Route path="admin/*" element={<AdminDashboard />} />
      </Routes>

      {authToast && <Toast message={authToast} kind="error" onClose={() => setAuthToast(null)} />}
    </section>
  );
}
