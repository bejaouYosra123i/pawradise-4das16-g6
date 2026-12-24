import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { getAccessToken } from '../auth/keycloak';
import { get } from './http';

describe('API authentication', () => {
  beforeEach(() => {
    vi.mocked(getAccessToken).mockResolvedValue('test-access-token');
    vi.stubGlobal('fetch', vi.fn());
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.clearAllMocks();
  });

  it('sends the Keycloak access token as a bearer token', async () => {
    vi.mocked(fetch).mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    await expect(get('/rescue/api/rescue/missions')).resolves.toEqual({ ok: true });

    const requestOptions = vi.mocked(fetch).mock.calls[0]?.[1];
    expect(new Headers(requestOptions?.headers).get('Authorization'))
      .toBe('Bearer test-access-token');
  });

  it('does not send an API request when no Keycloak token is available', async () => {
    vi.mocked(getAccessToken).mockRejectedValue(new Error('No active session'));

    await expect(get('/rescue/api/rescue/missions')).rejects.toMatchObject({
      status: 401,
      unavailable: false,
    });
    expect(fetch).not.toHaveBeenCalled();
  });
});
