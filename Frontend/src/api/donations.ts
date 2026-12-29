import { get, post, put } from './http';

export type Campaign = {
  _id: string;
  title: string;
  description?: string;
  goalAmount: number;
  currentAmount: number;
  currency: string;
  endDate: string;
  status: 'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';
};

export type NewCampaign = { title: string; description: string; goalAmount: number; endDate: string; shelterId: string };
export type Gift = { firstName: string; lastName: string; email: string; amount: number; userId: string | null };

export type Donor = { _id: string; firstName: string; lastName: string; email: string; userId?: string | null };
export type Sponsorship = { _id: string; donorId: string | Donor; targetType: 'ANIMAL' | 'ORGANIZATION'; animalId?: string; amount: number; currency?: string; frequency: 'ONE_TIME' | 'MONTHLY' | 'YEARLY'; status: 'ACTIVE' | 'PAUSED' | 'ENDED'; startDate?: string };
export type ResourceCategory = { _id: string; name: string; description?: string };
export type Resource = { _id: string; name: string; description?: string; categoryId: string | ResourceCategory; unit?: string; active: boolean };
export type ResourceInventory = { _id: string; resourceId: string | Resource; quantity: number; minThreshold: number; location?: string };
export type RequestItem = { resourceId: string; quantity: number };
export type ResourceRequest = { _id: string; requesterType: 'SHELTER' | 'RESCUE_TEAM'; requesterId: string; items: RequestItem[]; priority: 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT'; note?: string; status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'FULFILLED'; decision?: { decidedBy?: string; decidedAt?: string; reason?: string }; createdAt?: string };
export type AdoptionListing = { idAnimal: string | number; disponible: boolean };
export type Page<T> = { items: T[]; page: number; limit: number; total: number };

const base = '/donation/api/donations';
const resourcesBase = '/donation/api/resources';

async function getOrCreateDonor(donor: Omit<Gift, 'amount'>) {
  const email = donor.email.trim().toLowerCase();
  const found = await get<Page<Donor>>(`${base}/donors?email=${encodeURIComponent(email)}&limit=100`);
  return found.items[0]?._id ?? (await post<Donor>(`${base}/donors`, { ...donor, email }))._id;
}

export const donationsApi = {
  campaigns: async (): Promise<Campaign[]> => (await get<Page<Campaign>>(`${base}/campaigns?limit=100`)).items,

  createCampaign: (c: NewCampaign) =>
    post<Campaign>(`${base}/campaigns`, { ...c, status: 'ACTIVE', startDate: new Date().toISOString() }),

  /** Reuses the donor profile that has this email, or creates it, then records the donation. */
  donate: async (campaignId: string, { amount, ...donor }: Gift) => {
    const donorId = await getOrCreateDonor(donor);
    return post(base, { donorId, campaignId, amount });
  },

  sponsorships: async (): Promise<Sponsorship[]> => (await get<Page<Sponsorship>>(`${base}/sponsorships?limit=100`)).items,
  animals: async (): Promise<AdoptionListing[]> => {
    const result = await get<AdoptionListing[] | Page<AdoptionListing>>('/adoption/api/annonces');
    const listings: AdoptionListing[] = Array.isArray(result) ? result : result.items;
    return listings.filter(animal => animal.disponible);
  },
  sponsorAnimal: async (values: { firstName: string; lastName: string; email: string; userId: string | null; animalId: string; amount: number; frequency: Sponsorship['frequency'] }) => {
    const { firstName, lastName, email, userId, ...sponsorship } = values;
    const donorId = await getOrCreateDonor({ firstName, lastName, email, userId });
    return post(`${base}/sponsorships`, { ...sponsorship, targetType: 'ANIMAL', donorId });
  },

  categories: async (): Promise<ResourceCategory[]> => (await get<Page<ResourceCategory>>(`${resourcesBase}/categories?limit=100`)).items,
  createCategory: (body: { name: string; description?: string }) => post<ResourceCategory>(`${resourcesBase}/categories`, body),
  resources: async (): Promise<Resource[]> => (await get<Page<Resource>>(`${resourcesBase}?limit=100`)).items,
  createResource: (body: { name: string; description?: string; categoryId: string; unit?: string; active: boolean }) => post<Resource>(resourcesBase, body),
  inventory: async (): Promise<ResourceInventory[]> => (await get<Page<ResourceInventory>>(`${resourcesBase}/inventory?limit=100`)).items,
  createInventory: (body: { resourceId: string; quantity: number; minThreshold: number; location?: string }) => post<ResourceInventory>(`${resourcesBase}/inventory`, body),
  updateInventory: (id: string, body: { resourceId: string; quantity: number; minThreshold: number; location?: string }) => put<ResourceInventory>(`${resourcesBase}/inventory/${id}`, body),

  requests: async (): Promise<ResourceRequest[]> => (await get<Page<ResourceRequest>>(`${resourcesBase}/requests?limit=100`)).items,
  createRequest: (body: { requesterType: ResourceRequest['requesterType']; requesterId: string; items: RequestItem[]; priority: ResourceRequest['priority']; note?: string }) => post<ResourceRequest>(`${resourcesBase}/requests`, body),
  decideRequest: (id: string, body: { status: 'APPROVED' | 'REJECTED'; decision: NonNullable<ResourceRequest['decision']> }) => put<ResourceRequest>(`${resourcesBase}/requests/${id}`, body),
};
