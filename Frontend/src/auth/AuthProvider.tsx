import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { setAccessTokenProvider } from '../api/http';
import { initKeycloak, keycloak, login, logout, readAccessToken, register, rolesFromParsed } from './keycloak';

export type AuthState = {
  ready: boolean;
  authenticated: boolean;
  userId: string | null;
  name: string | null;
  email: string | null;
  roles: string[];
  hasRole: (...roles: string[]) => boolean;
  login: () => void;
  register: () => void;
  logout: () => void;
};

const guest: AuthState = {
  ready: true,
  authenticated: false,
  userId: null,
  name: null,
  email: null,
  roles: [],
  hasRole: () => false,
  login: () => undefined,
  register: () => undefined,
  logout: () => undefined,
};

const AuthContext = createContext<AuthState>(guest);

export function useAuth() {
  return useContext(AuthContext);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [snapshot, setSnapshot] = useState({ ready: false, authenticated: false, userId: null as string | null, name: null as string | null, email: null as string | null, roles: [] as string[] });

  useEffect(() => {
    setAccessTokenProvider(readAccessToken);
    let stop = false;
    const sync = () => {
      if (stop) return;
      const kc = keycloak();
      const parsed = kc.tokenParsed;
      setSnapshot({
        ready: true,
        authenticated: !!kc.authenticated,
        userId: kc.authenticated ? parsed?.sub ?? null : null,
        name: parsed?.preferred_username ?? parsed?.name ?? null,
        email: typeof parsed?.email === 'string' ? parsed.email : null,
        roles: rolesFromParsed(parsed),
      });
    };
    void initKeycloak().finally(sync);
    const timer = window.setInterval(() => {
      if (keycloak().authenticated) void readAccessToken().then(sync);
    }, 20000);
    return () => {
      stop = true;
      window.clearInterval(timer);
      setAccessTokenProvider(null);
    };
  }, []);

  const value = useMemo<AuthState>(() => ({
    ...snapshot,
    hasRole: (...roles) => roles.some((role) => snapshot.roles.includes(role)),
    login,
    register,
    logout,
  }), [snapshot]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function AuthMenu() {
  const auth = useAuth();
  if (!auth.ready) return <span className="nav-auth muted">…</span>;
  if (!auth.authenticated) {
    return (
      <>
        <button type="button" className="nav-auth" onClick={auth.login}>Connexion</button>
        <button type="button" className="nav-auth" onClick={auth.register}>Inscription</button>
      </>
    );
  }
  return (
    <button type="button" className="nav-auth" onClick={auth.logout} title={auth.email ?? auth.userId ?? ''}>
      Déconnexion
    </button>
  );
}
