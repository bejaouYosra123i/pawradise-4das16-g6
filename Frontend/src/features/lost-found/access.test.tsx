import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ApiError, request, setAccessTokenProvider } from '../../api/http';
import LostFoundError from './LostFoundError';
import { useSignInPrompt } from './useSignInPrompt';

const login = vi.fn();
vi.mock('../../auth/AuthProvider', () => ({
  useAuth: () => ({ authenticated: false, login }),
}));

function ProtectedAction() {
  const { requireSignIn, prompt } = useSignInPrompt();
  return <><button onClick={() => requireSignIn(() => { throw new Error('Unexpected action'); })}>Create report</button>{prompt}</>;
}

afterEach(() => { cleanup(); vi.unstubAllGlobals(); setAccessTokenProvider(null); login.mockClear(); });

describe('Lost & Found access', () => {
  it('prompts guests before protected actions', () => {
    render(<ProtectedAction />);
    fireEvent.click(screen.getByRole('button', { name: 'Create report' }));
    expect(screen.getByText('Sign in to perform this action.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));
    expect(login).toHaveBeenCalledOnce();
  });

  it.each([[401, 'Sign in required.', false], [403, 'Access denied.', false],
    [503, 'Service unavailable. Please retry.', true]])('handles HTTP %s', async (status, message, unavailable) => {
    setAccessTokenProvider(async () => null);
    vi.stubGlobal('fetch', vi.fn(async () => ({ ok: false, status, json: async () => ({ status }) })));
    const error = await request('/lost-found/api/reports').catch(e => e);
    expect(error).toBeInstanceOf(ApiError);
    if (!(error instanceof ApiError)) throw new Error("Expected ApiError");
    expect(error.message).toBe(message);
    expect(error.unavailable).toBe(unavailable);
    render(<LostFoundError error={error} retry={vi.fn()} />);
    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(screen.queryByRole('button', { name: 'Try again' }) !== null).toBe(status === 503);
  });
});
