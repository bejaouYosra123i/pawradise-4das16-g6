import { getAccessToken } from '../auth/keycloak';

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public unavailable = false,
    public body: unknown = null,
  ) {
    super(message);
  }
}

const base = '/api';

let accessTokenProvider: (() => Promise<string | null>) | null = null;

/** Branché par AuthProvider/Keycloak. Aucun jeton n’est envoyé tant que l’utilisateur n’est pas connecté. */
export function setAccessTokenProvider(provider: (() => Promise<string | null>) | null) {
  accessTokenProvider = provider;
}

function messageOf(data: unknown, status: number) {
  if (data && typeof data === 'object') {
    const body = data as Record<string, unknown>;
    if (typeof body.message === 'string' && body.message.trim()) return body.message;
    if (typeof body.detail === 'string' && body.detail.trim()) return body.detail;
    if (typeof body.error === 'string' && body.error.trim()) return body.error;
  }
  return `Request failed (${status})`;
}

export async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  let token: string | null = null;
  if (accessTokenProvider) {
    token = await accessTokenProvider();
  } else {
    try {
      token = await getAccessToken();
    } catch (e) {
      throw new ApiError(401, e instanceof Error ? e.message : 'Keycloak authentication failed.', false, e);
    }
  }

  try {
    const headers = new Headers(init.headers);
    if (!(init.body instanceof FormData) && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
    const r = await fetch(base + path, { ...init, headers });
    const data = await r.json().catch(() => null);
    if (!r.ok) {
      if (r.status === 401) window.dispatchEvent(new CustomEvent('pawradise-unauthorized', { detail: { path } }));
      if (r.status === 403) window.dispatchEvent(new CustomEvent('pawradise-forbidden', { detail: { path } }));
      throw new ApiError(
        r.status,
        r.status === 401 ? 'Sign in required.' : r.status === 403 ? 'Access denied.' :
          r.status >= 500 ? 'Service unavailable. Please retry.' : messageOf(data, r.status),
        r.status >= 500,
        data,
      );
    }
    return data as T;
  } catch (e) {
    if (e instanceof ApiError) throw e;
    throw new ApiError(0, 'Service unavailable. Please retry.', true);
  }
}

export const get = <T,>(p: string) => request<T>(p);
export const post = <T,>(p: string, b: unknown) => request<T>(p, { method: 'POST', body: JSON.stringify(b) });
export const put = <T,>(p: string, b: unknown) => request<T>(p, { method: 'PUT', body: JSON.stringify(b) });
export const del = <T,>(p: string) => request<T>(p, { method: 'DELETE' });
