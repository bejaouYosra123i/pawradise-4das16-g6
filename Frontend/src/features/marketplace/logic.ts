import { ApiError } from '../../api/http';
import type { SellerOrder } from '../../api/marketplace';

export function apiMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === 401) return 'Connexion requise ou session expirée.';
    if (error.status === 403) return error.message || 'Accès refusé pour votre rôle.';
    if (error.status === 0) return 'Passerelle indisponible. Vérifiez que la gateway tourne sur le port 8888.';
    return error.message;
  }
  return 'Une erreur inattendue est survenue.';
}

export type QuantityPlan =
  | { type: 'noop' }
  | { type: 'remove' }
  | { type: 'add'; quantity: number }
  | { type: 'replace'; quantity: number };

/** Le backend ajoute la quantité envoyée. Une baisse passe par suppression puis recréation. */
export function planQuantity(current: number, next: number): QuantityPlan {
  if (!Number.isInteger(next) || next < 0 || next === current) return { type: 'noop' };
  if (next === 0) return { type: 'remove' };
  if (next > current) return { type: 'add', quantity: next - current };
  return { type: 'replace', quantity: next };
}

export function money(value: number | string | null | undefined) {
  const amount = Number(value ?? 0);
  if (!Number.isFinite(amount)) return '— DT';
  return `${new Intl.NumberFormat('fr-TN', { minimumFractionDigits: 3, maximumFractionDigits: 3 }).format(amount)} DT`;
}

export function when(value: string | null | undefined) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value.replace('T', ' ').slice(0, 16);
  return new Intl.DateTimeFormat('fr-TN', { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export function salesByDay(orders: SellerOrder[]) {
  const totals = new Map<string, number>();
  orders.forEach((order) => {
    const day = (order.createdAt || '').slice(0, 10) || '—';
    totals.set(day, (totals.get(day) ?? 0) + Number(order.grossAmount || 0));
  });
  return [...totals.entries()]
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([label, value]) => ({ label, value }));
}

export function sumAmounts(values: Array<number | string>) {
  return values.reduce<number>((total, value) => total + (Number(value) || 0), 0);
}
