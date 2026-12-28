import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient } from '@tanstack/query-core';
import { QueryClientProvider } from '@tanstack/react-query';
import { ApiError } from '../../api/http';
import { apiMessage, money, planQuantity, salesByDay } from './logic';
import { Catalog } from './Catalog';
import { SellerDashboard } from './SellerDashboard';
import { AdminDashboard } from './AdminDashboard';

function renderWithProviders(ui: React.ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>{ui}</MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('Marketplace logic', () => {
  it('plans cart quantity updates accurately', () => {
    expect(planQuantity(2, 2)).toEqual({ type: 'noop' });
    expect(planQuantity(2, 0)).toEqual({ type: 'remove' });
    expect(planQuantity(2, 5)).toEqual({ type: 'add', quantity: 3 });
    expect(planQuantity(4, 2)).toEqual({ type: 'replace', quantity: 2 });
  });

  it('formats prices in DT and aggregates daily sales', () => {
    expect(money(25.5)).toContain('DT');
    expect(
      salesByDay([
        { orderId: 1, status: 'PAID', createdAt: '2026-12-20T10:00:00', grossAmount: 40, items: [] },
        { orderId: 2, status: 'PAID', createdAt: '2026-12-20T14:00:00', grossAmount: 15, items: [] },
        { orderId: 3, status: 'PAID', createdAt: '2026-12-19T09:00:00', grossAmount: 20, items: [] },
      ]),
    ).toEqual([
      { label: '2026-12-19', value: 20 },
      { label: '2026-12-20', value: 55 },
    ]);
  });

  it('maps HTTP status codes to clear English messages', () => {
    expect(apiMessage(new ApiError(401, 'Unauthorized'))).toContain('session');
    expect(apiMessage(new ApiError(403, 'Access denied'))).toBe('Access denied');
    expect(apiMessage(new ApiError(0, 'Network', true))).toContain('8888');
  });
});

describe('Marketplace UI & Role Guards', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renders products from API in Catalog', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation((input) => {
      const url = String(input);
      if (url.includes('/categories')) {
        return Promise.resolve(
          new Response(JSON.stringify([{ id: 1, name: 'Alimentation', description: null }]), { status: 200 }),
        );
      }
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              id: 10,
              name: 'Croquettes Premium',
              description: 'Pour chien adulte',
              price: 45.5,
              imageUrl: null,
              targetAnimal: 'DOG',
              stockQuantity: 12,
              available: true,
              lowStock: false,
              sellerId: 1,
              shopName: 'PawShop',
              categoryId: 1,
              categoryName: 'Alimentation',
            },
          ]),
          { status: 200 },
        ),
      );
    });

    renderWithProviders(<Catalog />);
    await waitFor(() => {
      expect(screen.getByText('Croquettes Premium')).toBeInTheDocument();
    });
    expect(screen.getByText(/PawShop/)).toBeInTheDocument();
  });

  it('blocks unauthenticated access to SellerDashboard and AdminDashboard', () => {
    renderWithProviders(<SellerDashboard />);
    expect(screen.getByText('Restricted seller space')).toBeInTheDocument();

    renderWithProviders(<AdminDashboard />);
    expect(screen.getByText('Restricted administration')).toBeInTheDocument();
  });
});
