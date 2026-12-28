import { get, post, put } from './http';

const root = '/donation/api';

export type PageResult<T> = { items: T[]; page: number; limit: number; total: number };

export type CampaignStatus = 'DRAFT' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';
export type Campaign = {
  _id: string;
  title: string;
  description?: string;
  goalAmount: number;
  currentAmount: number;
  spentAmount: number;
  currency?: string;
  startDate: string;
  endDate: string;
  status: CampaignStatus;
  shelterId: string;
};

export type CampaignReport = {
  campaign: {
    id: string;
    title: string;
    status: CampaignStatus;
    goalAmount: number;
    currentAmount: number;
    spentAmount: number;
    remainingBudget: number;
    progressPercent: number;
    donationsCount?: number;
    receiptsCount?: number;
  };
  marketplaceOrders: {
    available: boolean;
    count: number;
    totalOrdered: number;
    orders: { id: number; status: string; totalAmount: number | string; rescueMissionId?: number | null }[];
  };
  rescueMissions: {
    available: boolean;
    count: number;
    activeCount: number;
    completedCount: number;
    missions: { id: number; status: string }[];
  };
};

export type Donor = {
  _id: string;
  firstName: string;
  lastName: string;
  email: string;
  anonymous?: boolean;
};

export type SponsorshipStatus = 'ACTIVE' | 'PAUSED' | 'ENDED';
export type Sponsorship = {
  _id: string;
  donorId: Donor | string;
  targetType: 'ANIMAL' | 'ORGANIZATION';
  animalId?: string;
  shelterId?: string;
  amount: number;
  currency?: string;
  frequency: 'ONE_TIME' | 'MONTHLY' | 'YEARLY';
  startDate: string;
  endDate?: string;
  status: SponsorshipStatus;
};

export type SponsorshipSummary = {
  total: number;
  byStatus: Record<SponsorshipStatus, number>;
  activeByTarget: { ANIMAL: number; ORGANIZATION: number };
  activeMonthlyAmount: number;
};

export type SponsorshipInput = {
  donorId: string;
  targetType: 'ANIMAL' | 'ORGANIZATION';
  animalId?: string;
  shelterId?: string;
  amount: number;
  frequency: 'ONE_TIME' | 'MONTHLY' | 'YEARLY';
};

export type DonationReceipt = {
  _id: string;
  donationId?: { _id: string; amount?: number } | string;
  orderId?: string;
  campaignId?: string;
  type: 'DONATION' | 'CAMPAIGN_ORDER';
  receiptNumber: string;
  amount: number;
  currency?: string;
  issuedAt: string;
};

export type ResourceItem = {
  _id: string;
  name: string;
  unit?: string;
  active?: boolean;
};

export type InventoryItem = {
  _id: string;
  resourceId: ResourceItem | string;
  quantity: number;
  minThreshold: number;
  location?: string;
};

export type ResourceRequest = {
  _id: string;
  requesterType: 'SHELTER' | 'RESCUE_TEAM';
  requesterId: string;
  rescueMissionId?: string;
  priority: 'LOW' | 'NORMAL' | 'HIGH' | 'URGENT';
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'FULFILLED';
  note?: string;
  items: { resourceId: string; quantity: number }[];
  createdAt?: string;
};

export const donationApi = {
  campaigns: () => get<PageResult<Campaign>>(`${root}/donations/campaigns?limit=50`),
  campaignReport: (id: string) => get<CampaignReport>(`${root}/donations/campaigns/${encodeURIComponent(id)}/report`),
  donors: () => get<PageResult<Donor>>(`${root}/donations/donors?limit=50`),
  sponsorships: () => get<PageResult<Sponsorship>>(`${root}/donations/sponsorships?limit=50`),
  sponsorshipSummary: () => get<SponsorshipSummary>(`${root}/donations/sponsorships/summary`),
  createSponsorship: (body: SponsorshipInput) => post<Sponsorship>(`${root}/donations/sponsorships`, body),
  pauseSponsorship: (id: string) => put<Sponsorship>(`${root}/donations/sponsorships/${encodeURIComponent(id)}/pause`, {}),
  resumeSponsorship: (id: string) => put<Sponsorship>(`${root}/donations/sponsorships/${encodeURIComponent(id)}/resume`, {}),
  endSponsorship: (id: string) => put<Sponsorship>(`${root}/donations/sponsorships/${encodeURIComponent(id)}/end`, {}),
  receipts: () => get<PageResult<DonationReceipt>>(`${root}/donations/receipts?limit=50`),
  generateReceipt: (donationId: string) => post<DonationReceipt>(`${root}/donations/receipts/generate/${encodeURIComponent(donationId)}`, {}),
  inventory: () => get<PageResult<InventoryItem>>(`${root}/resources/inventory?limit=50`),
  resourceRequests: () => get<PageResult<ResourceRequest>>(`${root}/resources/requests?limit=50`),
};
