import { describe, expect, it, vi } from 'vitest';
import { runSetupSteps } from './labRunner';
import { post } from '../../api/http';

describe('Lab setup runner', () => {
  it('runs gateway requests in order with mocked fetch', async () => {
    const fetcher = vi.fn().mockResolvedValueOnce({ ok: true, json: async () => ({ id: 1 }) })
      .mockResolvedValueOnce({ ok: false, status: 409, json: async () => ({ error: 'Conflict' }) });
    vi.stubGlobal('fetch', fetcher);
    try {
      const results = await runSetupSteps([
        { label: 'record', run: () => post('/vetcare/api/vetcare/medical-records', { animalId: 1 }) },
        { label: 'report', run: () => post('/lost-found/api/found-reports', {}) },
      ]);
      expect(fetcher.mock.calls.map(call => call[0])).toEqual(['/api/vetcare/api/vetcare/medical-records', '/api/lost-found/api/found-reports']);
      expect(results).toMatchObject([{ ok: true }, { ok: false, error: 'Conflict' }]);
    } finally { vi.unstubAllGlobals(); }
  });
  it('runs mocked setup calls in order and records successes', async () => {
    const order: number[] = [];
    const results = await runSetupSteps([{ label: 'first', run: async () => { order.push(1); return { id: 1 }; } }, { label: 'second', run: async () => { order.push(2); return { id: 2 }; } }]);
    expect(order).toEqual([1, 2]);
    expect(results.map((x) => x.ok)).toEqual([true, true]);
  });
  it('stops at a failed call and records its message', async () => {
    const later = vi.fn();
    const results = await runSetupSteps([{ label: 'failed', run: async () => { throw new Error('409 conflict'); } }, { label: 'later', run: later }]);
    expect(results[0]).toMatchObject({ ok: false, error: '409 conflict' });
    expect(later).not.toHaveBeenCalled();
  });
});
