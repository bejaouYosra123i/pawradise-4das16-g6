export interface LostReport {
  id: number;
  reporterId: string;
  reportType: string;
  petName: string;
  animalType: string;
  breed: string;
  color: string;
  size: string;
  distinctiveMarks: string;
  description: string;
  lostDate: string;
  city: string;
  latitude: number;
  longitude: number;
  animalId: number | null;
  status: string;
  openedAt: string;
  closedAt: string | null;
  medicalCheck: string;
  medicalPriority: boolean;
  criticalWindowHours: number | null;
  medicalDeadline: string | null;
  medicalAlert: string | null;
}

export interface FoundReport {
  id: number;
  reporterId: string;
  reportType: string;
  animalType: string;
  breed: string;
  color: string;
  size: string;
  distinctiveMarks: string;
  description: string;
  foundDate: string;
  city: string;
  latitude: number;
  longitude: number;
  animalId: number | null;
  injured: boolean;
  status: string;
  openedAt: string;
  closedAt: string | null;
  adoptionListingId: number | null;
  closureReason: string | null;
  closureNote: string | null;
  rescueReferralSent: boolean;
}

export interface ClaimVerificationResult {
  claimId: number;
  reportId: number;
  score: number;
  decision: string;
  details: string[];
}

export interface HandoverResult {
  reportId: number;
  decision: string;
  conditions: string[];
  blockers: string[];
}

export interface AdoptionTransferResult {
  adoptionListingId: number;
  idAnimal: string;
  daysWaited: number;
  description: string;
}

export interface UrgentLostReport {
  report: LostReport;
  hoursLeft: number;
  overdue: boolean;
}

export interface OwnershipClaim {
  id: number;
  reportId: number;
  claimantId: string;
  message: string;
  status: string;
  declaredBloodType: string;
  declaredAllergies: string;
  declaredConditions: string;
  verificationScore: number | null;
  verificationDecision: string | null;
  createdAt: string;
}

export interface Sighting {
  id: number;
  reportId: number;
  observerId: string;
  latitude: number;
  longitude: number;
  comment: string;
  createdAt: string;
}
