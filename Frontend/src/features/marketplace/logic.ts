import { ApiError } from '../../api/http';
import type { SellerOrder } from '../../api/marketplace';

export function apiMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === 401) return 'Sign-in required or session expired.';
    if (error.status === 403) return error.message || 'Access denied for your role.';
    if (error.status === 0) return 'Gateway unavailable. Check that the gateway is running on port 8888.';
    return error.message;
  }
  return 'An unexpected error occurred.';
}

export type QuantityPlan =
  | { type: 'noop' }
  | { type: 'remove' }
  | { type: 'add'; quantity: number }
  | { type: 'replace'; quantity: number };

/** The backend adds the sent quantity; decreasing requires removing and re-creating the item. */
export function planQuantity(current: number, next: number): QuantityPlan {
  if (!Number.isInteger(next) || next < 0 || next === current) return { type: 'noop' };
  if (next === 0) return { type: 'remove' };
  if (next > current) return { type: 'add', quantity: next - current };
  return { type: 'replace', quantity: next };
}

export function money(value: number | string | null | undefined) {
  const amount = Number(value ?? 0);
  if (!Number.isFinite(amount)) return '- DT';
  return `${new Intl.NumberFormat('en-GB', { minimumFractionDigits: 3, maximumFractionDigits: 3 }).format(amount)} DT`;
}

export function when(value: string | null | undefined) {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value.replace('T', ' ').slice(0, 16);
  return new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export function salesByDay(orders: SellerOrder[]) {
  const totals = new Map<string, number>();
  orders.forEach((order) => {
    const day = (order.createdAt || '').slice(0, 10) || '-';
    totals.set(day, (totals.get(day) ?? 0) + Number(order.grossAmount || 0));
  });
  return [...totals.entries()]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([label, value]) => ({ label, value }));
}

export function sumAmounts(values: Array<number | string>) {
  return values.reduce<number>((total, value) => total + (Number(value) || 0), 0);
}
