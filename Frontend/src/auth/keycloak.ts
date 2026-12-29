import Keycloak, { type KeycloakTokenParsed } from 'keycloak-js';

const url = import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180';
const realm = import.meta.env.VITE_KEYCLOAK_REALM || 'pawradise';
const clientId =
  import.meta.env.VITE_KEYCLOAK_CLIENT_ID ||
  import.meta.env.VITE_KEYCLOAK_CLIENT ||
  'pawradise-frontend';

let client: Keycloak | null = null;
let starting: Promise<boolean> | null = null;

export function keycloak(): Keycloak {
  if (!client) client = new Keycloak({ url, realm, clientId });
  return client;
}

export function rolesFromParsed(parsed: KeycloakTokenParsed | undefined): string[] {
  const roles = parsed?.realm_access?.roles;
  return Array.isArray(roles) ? roles.filter((role): role is string => typeof role === 'string') : [];
}

/**
 * Initializes Keycloak once in check-sso mode (PKCE S256).
 * Does not block public browsing if the user is signed out or Keycloak is offline.
 */
export function initKeycloak(): Promise<boolean> {
  if (!starting) {
    const kc = keycloak();
    const init = kc.init({
      onLoad: 'check-sso',
      flow: 'standard',
      pkceMethod: 'S256',
      checkLoginIframe: false,
      silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
    });
    starting = Promise.race([
      init,
      new Promise<boolean>((_, reject) => {
        window.setTimeout(() => reject(new Error('Keycloak timeout')), 6000);
      }),
    ]).catch(() => false);
  }
  return starting;
}

export function initializeKeycloak(): Promise<boolean> {
  return initKeycloak();
}

export async function readAccessToken(): Promise<string | null> {
  const kc = keycloak();
  if (!kc.authenticated) return null;
  try {
    await kc.updateToken(30);
  } catch {
    return null;
  }
  return kc.token ?? null;
}

export async function getAccessToken(): Promise<string> {
  const kc = keycloak();
  if (!kc.authenticated || !kc.token) {
    throw new Error('You are not signed in to Keycloak.');
  }

  try {
    await kc.updateToken(30);
  } catch {
    await login();
    throw new Error('Your Keycloak session expired. Signing in again.');
  }

  if (!kc.token) {
    throw new Error('Keycloak did not provide an access token.');
  }

  return kc.token;
}

export function getUsername(): string {
  return keycloak().tokenParsed?.preferred_username || 'Signed in';
}

export function login(): Promise<void> {
  return keycloak().login({ redirectUri: window.location.href });
}

export function register(): Promise<void> {
  return keycloak().register({ redirectUri: window.location.href });
}

export function isAdmin(): boolean {
  return rolesFromParsed(keycloak().tokenParsed).includes('ADMIN');
}

export function logout(): Promise<void> {
  return keycloak().logout({ redirectUri: window.location.origin });
}
