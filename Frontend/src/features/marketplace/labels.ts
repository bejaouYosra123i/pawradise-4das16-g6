export const animals = [
  { id: 'DOG', label: 'Chien' },
  { id: 'CAT', label: 'Chat' },
  { id: 'BIRD', label: 'Oiseau' },
  { id: 'FISH', label: 'Poisson' },
  { id: 'RODENT', label: 'Rongeur' },
  { id: 'OTHER', label: 'Autre' },
] as const;

export const deliveryStatuses = [
  { id: 'PREPARING', label: 'En préparation' },
  { id: 'SHIPPED', label: 'Expédiée' },
  { id: 'DELIVERED', label: 'Livrée' },
  { id: 'RETURNED', label: 'Retournée' },
] as const;

const labels: Record<string, string> = {
  PENDING: 'En attente',
  ACTIVE: 'Active',
  SUSPENDED: 'Suspendue',
  PAID: 'Payée',
  SHIPPED: 'Expédiée',
  DELIVERED: 'Livrée',
  CANCELLED: 'Annulée',
  REFUNDED: 'Remboursée',
  PREPARING: 'En préparation',
  RETURNED: 'Retournée',
  SUCCESS: 'Réussi',
  FAILED: 'Échoué',
  CARD_TEST: 'Carte simulée',
  CASH_ON_DELIVERY: 'À la livraison',
  NORMAL: 'Normale',
  EXPRESS: 'Express',
  DOG: 'Chien',
  CAT: 'Chat',
  BIRD: 'Oiseau',
  FISH: 'Poisson',
  RODENT: 'Rongeur',
  OTHER: 'Autre',
  CUSTOMER: 'Client',
};

export function labelOf(value: string | null | undefined) {
  if (!value) return '—';
  return labels[value] ?? value;
}
