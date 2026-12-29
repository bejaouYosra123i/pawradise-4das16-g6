import { del, get, post, put, request } from './http';

export type RequestStatus = 'PENDING' | 'MISSION_CREATED' | 'CLOSED' | 'DISCARDED';
export type UrgencyLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type MissionStatus = 'PROPOSED' | 'ASSIGNED' | 'ON_SITE' | 'COMPLETED';
export type MissionOutcome =
  | 'ANIMAL_SECURED'
  | 'REFERRED_TO_VET'
  | 'TRANSFERRED_TO_SHELTER'
  | 'ANIMAL_NOT_FOUND';
export type TeamType = 'VET' | 'ASSOCIATION' | 'VOLUNTEER';
export type TeamStatus = 'AVAILABLE' | 'ON_MISSION' | 'OFF_DUTY';
export type ResourceStatus = 'REQUESTED' | 'ALLOCATED' | 'REJECTED';

export type RescueRequest = {
  id: number;
  animalId: number | null;
  animalType: string;
  reporterName: string;
  reporterPhone: string | null;
  description: string;
  photoUrl: string | null;
  locationAddress: string;
  urgencyLevel: UrgencyLevel;
  urgencyScore: number | null;
  status: RequestStatus;
  reportedAt: string | null;
  sourceReportId: number | null;
  triageNotes: string | null;
};

export type RescueRequestInput = {
  animalId: number | null;
  animalType: string;
  reporterName: string;
  reporterPhone: string | null;
  description: string;
  photoUrl: string | null;
  locationAddress: string;
  urgencyLevel: UrgencyLevel;
};

export type RescueMission = {
  id: number;
  missionCode: string;
  status: MissionStatus;
  createdAt: string | null;
  startedAt: string | null;
  completedAt: string | null;
  animalCondition: string | null;
  outcome: MissionOutcome | null;
  readyForAdoption: boolean | null;
  requestId: number;
  teamId: number | null;
};

export type RescueMissionInput = {
  requestId: number;
  missionCode: string;
  animalCondition: string | null;
};

export type RescueTeam = {
  id: number;
  name: string;
  type: TeamType;
  status: TeamStatus;
  description: string | null;
  baseZone: string;
  rating: number | null;
  available: boolean;
};

export type RescueTeamInput = {
  name: string;
  type: TeamType;
  description: string | null;
  baseZone: string;
  rating: number | null;
};

export type ResourceRequirement = {
  id: number;
  itemName: string;
  quantity: number;
  status: ResourceStatus;
  missionId: number;
  externalResourceId: string | null;
  externalRequestId: string | null;
};

export type ResourceRequirementInput = {
  missionId: number;
  itemName: string;
  quantity: number;
};

export type MissionResourceItem = { itemName: string; quantity: number };

export type VetMedicalRecord = {
  id: number;
  animalId: number;
  bloodType: string | null;
  allergies: string | null;
  chronicConditions: string | null;
};

export type VetVaccinationStatus = {
  animalId: number;
  upToDate: boolean;
  overdueVaccines?: string[];
};

export type RescueAssignmentResponse = {
  mission: RescueMission;
  assignedTeam: RescueTeam;
  selectionStrategy: string;
  decisionReason: string;
  vetCareChecked: boolean;
  medicalRisk: boolean;
  medicalRecord: VetMedicalRecord | null;
  vaccinationStatus: VetVaccinationStatus | null;
};

export type MissionLogisticsResponse = {
  missionId: number;
  missionCode: string;
  teamId: number | null;
  donationRequestId: string | null;
  donationRequestStatus: string | null;
  computedPriority: string | null;
  lowStockWarnings: string[] | null;
  requirements: ResourceRequirement[] | null;
};

export type HybridProcurementResponse = {
  missionId: number;
  missionCode: string;
  teamId: number | null;
  donationRequestId: string | null;
  donationPriority: string | null;
  lowStockWarnings: string[] | null;
  marketplaceOrderId: number | null;
  marketplaceTrackingNumber: string | null;
  marketplaceTotalAmount: number | null;
  marketplacePaymentStatus: string | null;
  requirements: ResourceRequirement[] | null;
  procurementSummary: string | null;
};

export type MissionDispatchResponse = {
  assignment: RescueAssignmentResponse;
  logistics: MissionLogisticsResponse | null;
  dispatchSummary: string;
};

export type MissionCompleteResponse = {
  mission: RescueMission;
  missionCompletedEventPublished: boolean;
  adoptionEventPublished: boolean;
  eventSummary: string;
};

const base = '/rescue/api/rescue';

export const animalRescueApi = {
  listRequests: (status?: RequestStatus) =>
    get<RescueRequest[]>(`${base}/requests${status ? `?status=${status}` : ''}`),
  createRequest: (input: RescueRequestInput) =>
    post<RescueRequest>(`${base}/requests`, input),
  updateRequest: (id: number, input: RescueRequestInput) =>
    put<RescueRequest>(`${base}/requests/${id}`, input),
  deleteRequest: (id: number) => del<void>(`${base}/requests/${id}`),

  listMissions: (status?: MissionStatus) =>
    get<RescueMission[]>(`${base}/missions${status ? `?status=${status}` : ''}`),
  createMission: (input: RescueMissionInput) =>
    post<RescueMission>(`${base}/missions`, input),
  updateMission: (id: number, input: RescueMissionInput) =>
    put<RescueMission>(`${base}/missions/${id}`, input),
  deleteMission: (id: number) => del<void>(`${base}/missions/${id}`),
  assignTeam: (missionId: number, teamId: number) =>
    request<RescueAssignmentResponse>(`${base}/missions/${missionId}/assign-team/${teamId}`, { method: 'POST' }),
  smartAssign: (missionId: number) =>
    request<RescueAssignmentResponse>(`${base}/missions/${missionId}/smart-assign`, { method: 'POST' }),
  dispatch: (missionId: number, input: { items: MissionResourceItem[]; note: string | null }) =>
    post<MissionDispatchResponse>(`${base}/missions/${missionId}/dispatch`, input),
  requestResources: (
    missionId: number,
    input: { items: MissionResourceItem[]; note: string | null },
  ) => post<MissionLogisticsResponse>(`${base}/missions/${missionId}/request-resources`, input),
  procureResources: (
    missionId: number,
    input: { items: MissionResourceItem[]; paymentMethod: string | null; note: string | null },
  ) => post<HybridProcurementResponse>(`${base}/missions/${missionId}/procure-resources`, input),
  syncResources: (missionId: number) =>
    request<MissionLogisticsResponse>(`${base}/missions/${missionId}/sync-resources`, { method: 'POST' }),
  startMission: (missionId: number) =>
    request<RescueMission>(`${base}/missions/${missionId}/start`, { method: 'POST' }),
  completeMission: (
    missionId: number,
    input: {
      outcome: MissionOutcome;
      animalCondition: string | null;
      readyForAdoption: boolean;
    },
  ) => post<MissionCompleteResponse>(`${base}/missions/${missionId}/complete`, input),

  listTeams: (status?: TeamStatus) =>
    get<RescueTeam[]>(`${base}/teams${status ? `?status=${status}` : ''}`),
  createTeam: (input: RescueTeamInput) => post<RescueTeam>(`${base}/teams`, input),
  updateTeam: (id: number, input: RescueTeamInput) =>
    put<RescueTeam>(`${base}/teams/${id}`, input),
  deleteTeam: (id: number) => del<void>(`${base}/teams/${id}`),

  listResources: (status?: ResourceStatus, missionId?: number) => {
    const params = new URLSearchParams();
    if (status) params.set('status', status);
    if (missionId !== undefined) params.set('missionId', String(missionId));
    const query = params.toString();
    return get<ResourceRequirement[]>(`${base}/resources${query ? `?${query}` : ''}`);
  },
  createResource: (input: ResourceRequirementInput) =>
    post<ResourceRequirement>(`${base}/resources`, input),
  updateResource: (id: number, input: ResourceRequirementInput) =>
    put<ResourceRequirement>(`${base}/resources/${id}`, input),
  deleteResource: (id: number) => del<void>(`${base}/resources/${id}`),
};
