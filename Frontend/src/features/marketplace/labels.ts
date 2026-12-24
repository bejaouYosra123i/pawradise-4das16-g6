export const animals = [
  { id: 'DOG', label: 'Dog' },
  { id: 'CAT', label: 'Cat' },
  { id: 'BIRD', label: 'Bird' },
  { id: 'FISH', label: 'Fish' },
  { id: 'RODENT', label: 'Rodent' },
  { id: 'OTHER', label: 'Other' },
] as const;

export const deliveryStatuses = [
  { id: 'PREPARING', label: 'Preparing' },
  { id: 'SHIPPED', label: 'Shipped' },
  { id: 'DELIVERED', label: 'Delivered' },
  { id: 'RETURNED', label: 'Returned' },
] as const;

const labels: Record<string, string> = {
  PENDING: 'Pending',
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  PAID: 'Paid',
  SHIPPED: 'Shipped',
  DELIVERED: 'Delivered',
  CANCELLED: 'Cancelled',
  REFUNDED: 'Refunded',
  PREPARING: 'Preparing',
  RETURNED: 'Returned',
  SUCCESS: 'Succeeded',
  FAILED: 'Failed',
  CARD_TEST: 'Test Card',
  CASH_ON_DELIVERY: 'Cash on Delivery',
  NORMAL: 'Standard',
  EXPRESS: 'Express',
  DOG: 'Dog',
  CAT: 'Cat',
  BIRD: 'Bird',
  FISH: 'Fish',
  RODENT: 'Rodent',
  OTHER: 'Other',
  CUSTOMER: 'Customer',
};

export function labelOf(value: string | null | undefined) {
  if (!value) return '-';
  return labels[value] ?? value;
}
