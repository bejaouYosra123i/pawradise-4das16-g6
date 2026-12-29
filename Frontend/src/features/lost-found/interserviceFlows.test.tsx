import { afterEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import LostFoundDetail from './LostFoundDetail';
import LabPage from './LabPage';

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
    expect(await screen.findByText('Mission active', {}, { timeout: 5000 })).toBeInTheDocument();
    expect(screen.getByText('Check vaccine')).toBeInTheDocument();
  });

  it('opens a lab scenario and runs its preparation', async () => {
    const fetcher = vi.fn(async () => ({ ok: true, json: async () => ({ id: 7, status: 'UP' }) }));
    vi.stubGlobal('fetch', fetcher);
    renderPage(<LabPage />);
    fireEvent.click(screen.getAllByRole('button', { name: 'Try it' })[0]);
    fireEvent.click(screen.getByRole('button', { name: 'Prepare demo data' }));
    await waitFor(() => expect(screen.getByText(/✓ VetCare medical record/)).toBeInTheDocument());
    expect(fetcher).toHaveBeenCalledWith('/api/vetcare/api/vetcare/medical-records', expect.objectContaining({ method: 'POST' }));
  });
});
