vi.mock('../../auth/AuthProvider', () => ({ useAuth: () => ({ authenticated: true, userId: 'subject-42', hasRole: (role: string) => role === 'ADMIN' }) }));
import { afterEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import LostFoundDetail from './LostFoundDetail';

vi.mock('./LeafletMap', () => ({ default: () => <div>Map</div> }));

function renderPage(page: React.ReactNode) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<QueryClientProvider client={client}><MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>{page}</MemoryRouter></QueryClientProvider>);
}

afterEach(() => vi.unstubAllGlobals());

describe('inter-service flows', () => {
  it('shows a blocked handover response as a result', async () => {
    const fetcher = vi.fn(async (url: string) => {
      if (url.endsWith('/handover')) return { ok: false, status: 409, json: async () => ({ reportId: 42, decision: 'BLOCKED', blockers: ['Mission active'], conditions: ['Check vaccine'] }) };
      if (url.endsWith('/reports/42')) return { ok: true, json: async () => ({ id: 42, reportType: 'FOUND', status: 'CLAIMED', animalType: 'Dog', latitude: null, longitude: null }) };
      return { ok: true, json: async () => [] };
    });
    vi.stubGlobal('fetch', fetcher);
    renderPage(<LostFoundDetail id={42} onEdit={() => {}} onDeleted={() => {}} />);
    fireEvent.click(await screen.findByRole('button', { name: /Hand over to owner/ }, { timeout: 5000 }));
    expect(await screen.findByText(/run the final safety checks/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /confirm/i }));
    expect(await screen.findByText('Mission active', {}, { timeout: 5000 })).toBeInTheDocument();
    expect(screen.getByText('Check vaccine')).toBeInTheDocument();
  });


});

