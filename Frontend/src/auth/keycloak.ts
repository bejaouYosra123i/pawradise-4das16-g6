import Keycloak from 'keycloak-js';

const keycloak = new Keycloak({
  url: import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8180',
  realm: import.meta.env.VITE_KEYCLOAK_REALM || 'pawradise',
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'pawradise-frontend',
});

let initialization: Promise<boolean> | undefined;

export function initializeKeycloak(): Promise<boolean> {
  initialization ??= keycloak.init({
    onLoad: 'login-required',
    flow: 'standard',
    pkceMethod: 'S256',
    checkLoginIframe: false,
  });
  return initialization;
}

export function login(): Promise<void> {
  return keycloak.login({ redirectUri: window.location.href });
}

export async function getAccessToken(): Promise<string> {
  if (!keycloak.authenticated || !keycloak.token) {
    throw new Error('You are not signed in to Keycloak.');
  }

  try {
    await keycloak.updateToken(30);
  } catch {
    await login();
    throw new Error('Your Keycloak session expired. Signing in again.');
  }

  if (!keycloak.token) {
    throw new Error('Keycloak did not provide an access token.');
  }

  return keycloak.token;
}

export function getUsername(): string {
  return keycloak.tokenParsed?.preferred_username || 'Signed in';
}

export function isAdmin(): boolean {
  return !!keycloak.tokenParsed?.realm_access?.roles?.includes('ADMIN');
}

export function logout(): Promise<void> {
  return keycloak.logout({ redirectUri: window.location.origin });
}
