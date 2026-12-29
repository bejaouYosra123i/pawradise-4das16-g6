import { ApiError } from '../../api/http';
import type {
  MissionOutcome,
  MissionStatus,
  UrgencyLevel,
} from '../../api/animal-rescue';

export type SamplePhotoPreset = {
  id: string;
  label: string;
  species: string;
  url: string;
};

export const SAMPLE_RESCUE_PHOTOS: SamplePhotoPreset[] = [
  { id: 'dog', label: 'Injured dog', species: 'Dog', url: '/assets/rescue/dog-rescue.jpg' },
  { id: 'cat', label: 'Rescued kitten', species: 'Cat', url: '/assets/rescue/cat-rescue.jpg' },
  { id: 'bird', label: 'Garden bird', species: 'Bird', url: '/assets/rescue/bird-rescue.jpg' },
  { id: 'harbor', label: 'Stray harbor dog', species: 'Dog', url: '/assets/rescue/dog-harbor.jpg' },
  { id: 'puppy', label: 'Recovered puppy', species: 'Puppy', url: '/assets/rescue/puppy-rescue.jpg' },
];

export const MISSION_STEPS: { status: MissionStatus; label: string }[] = [
  { status: 'PROPOSED', label: 'Proposed' },
  { status: 'ASSIGNED', label: 'Assigned' },
  { status: 'ON_SITE', label: 'On Site' },
  { status: 'COMPLETED', label: 'Completed' },
];

export function formatEnumLabel(value: string): string {
  return value
    .toLowerCase()
    .replaceAll('_', ' ')
    .replace(/\b\w/g, (letter) => letter.toUpperCase());
}

export function formatDateTime(value: string | null): string {
  if (!value) return '--';
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString('en-GB');
}

export function sanitizePhotoUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  const trimmed = url.trim();
  if (!trimmed) return null;
  if (
    trimmed.startsWith('/assets/')
    || trimmed.startsWith('http://')
    || trimmed.startsWith('https://')
    || trimmed.startsWith('data:image/')
  ) {
    return trimmed;
  }
  return null;
}

export function fallbackPhotoForAnimal(animalType: string | null | undefined, seed = 0): string {
  const normalized = (animalType ?? '').toLowerCase();
  if (normalized.includes('cat') || normalized.includes('chat') || normalized.includes('kitten')) {
    return '/assets/rescue/cat-rescue.jpg';
  }
  if (normalized.includes('bird') || normalized.includes('oiseau') || normalized.includes('robin')) {
    return '/assets/rescue/bird-rescue.jpg';
  }
  if (normalized.includes('puppy') || normalized.includes('chiot')) {
    return '/assets/rescue/puppy-rescue.jpg';
  }
  if (normalized.includes('dog') || normalized.includes('chien')) {
    return seed % 2 === 1 ? '/assets/rescue/dog-harbor.jpg' : '/assets/rescue/dog-rescue.jpg';
  }
  return '/assets/rescue/puppy-rescue.jpg';
}

export function resolveAnimalPhoto(
  photoUrl: string | null | undefined,
  animalType: string | null | undefined,
  seed = 0,
): { src: string; isFallback: boolean; hasCustomUrl: boolean } {
  const safe = sanitizePhotoUrl(photoUrl);
  if (safe) {
    return { src: safe, isFallback: false, hasCustomUrl: true };
  }
  return {
    src: fallbackPhotoForAnimal(animalType, seed),
    isFallback: true,
    hasCustomUrl: Boolean(photoUrl && photoUrl.trim()),
  };
}

export function isHighRiskUrgency(level: UrgencyLevel | null | undefined): boolean {
  return level === 'CRITICAL' || level === 'HIGH';
}

export function urgencyMeterScore(level: UrgencyLevel, score: number | null): number {
  if (typeof score === 'number' && !Number.isNaN(score)) {
    return Math.max(0, Math.min(100, score));
  }
  switch (level) {
    case 'CRITICAL':
      return 100;
    case 'HIGH':
      return 70;
    case 'MEDIUM':
      return 40;
    case 'LOW':
    default:
      return 10;
  }
}

export function detectMedicalAlert(
  condition: string | null | undefined,
  outcome: MissionOutcome | null | undefined,
  urgencyLevel?: UrgencyLevel | null,
  status?: MissionStatus | null,
): { flagged: boolean; reasons: string[] } {
  const reasons: string[] = [];

  if (status !== 'COMPLETED' && urgencyLevel && isHighRiskUrgency(urgencyLevel)) {
    reasons.push(
      urgencyLevel === 'CRITICAL'
        ? 'Critical triage priority (score 100)'
        : 'High urgency case requiring fast response',
    );
  }

  if (outcome === 'ANIMAL_NOT_FOUND') {
    reasons.push('Animal not located during sweep');
  } else if (outcome === 'REFERRED_TO_VET') {
    reasons.push('Emergency veterinary referral required');
  }

  const text = (condition ?? '').toLowerCase();
  if (text.includes('allerg')) {
    reasons.push('VetCare allergy alert detected');
  }
  if (text.includes('patholog') || text.includes('chronic')) {
    reasons.push('VetCare chronic condition noted');
  }
  if (text.includes('vaccin') && (text.includes('non') || text.includes('overdue'))) {
    reasons.push('Overdue vaccinations reported');
  }
  if (
    text.includes('fractur')
    || text.includes('detresse')
    || text.includes('respirat')
    || text.includes('blesse')
    || text.includes('injur')
    || text.includes('bleed')
  ) {
    reasons.push('Acute injury or clinical distress');
  }

  return { flagged: reasons.length > 0, reasons };
}

export type StructuredErrorInfo = {
  status: number | null;
  title: string;
  message: string;
  fields: Array<[string, string]>;
  tip: string | null;
};

export function extractErrorInfo(error: unknown): StructuredErrorInfo {
  if (error instanceof ApiError) {
    const body = error.body as { fields?: Record<string, unknown> } | null;
    const fields: Array<[string, string]> = [];
    if (body && typeof body === 'object' && body.fields && typeof body.fields === 'object') {
      for (const [k, v] of Object.entries(body.fields)) {
        if (typeof v === 'string' && v.trim()) {
          fields.push([k, v]);
        }
      }
    }

    const meta: Record<number, { title: string; tip: string }> = {
      400: {
        title: 'Validation check failed (HTTP 400)',
        tip: 'Verify the required fields and values highlighted below.',
      },
      401: {
        title: 'Authentication required (HTTP 401)',
        tip: 'Sign in via Keycloak so your JWT Bearer token is attached.',
      },
      403: {
        title: 'Insufficient permissions (HTTP 403)',
        tip: 'Your current account lacks the RESCUE_SERVICE or ADMIN role for this action.',
      },
      404: {
        title: 'Resource not found (HTTP 404)',
        tip: 'The target record or remote animal profile does not exist yet.',
      },
      409: {
        title: 'Business rule conflict (HTTP 409)',
        tip: 'This workflow transition or VetCare eligibility rule blocked the operation.',
      },
      503: {
        title: 'Dependent microservice unavailable (HTTP 503)',
        tip: 'Circuit breaker open or VetCare / Donation / Marketplace is offline.',
      },
    };

    const statusMeta = meta[error.status];
    return {
      status: error.status || null,
      title: statusMeta?.title ?? `Request error${error.status ? ` (HTTP ${error.status})` : ''}`,
      message: error.message || 'The request could not be completed.',
      fields,
      tip: statusMeta?.tip ?? (error.unavailable ? 'Verify Gateway and microservices health.' : null),
    };
  }

  return {
    status: null,
    title: 'Operation warning',
    message: error instanceof Error ? error.message : 'The request could not be completed.',
    fields: [],
    tip: null,
  };
}
