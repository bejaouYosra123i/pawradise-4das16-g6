import { useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Activity,
  AlertCircle,
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  Camera,
  CheckCircle2,
  Clock,
  Eye,
  Filter,
  Heart,
  MapPin,
  Maximize2,
  Package,
  Pencil,
  Phone,
  Plus,
  RefreshCw,
  Search,
  Settings2,
  ShieldAlert,
  Sparkles,
  Star,
  Stethoscope,
  Trash2,
  User,
  X,
} from 'lucide-react';
import { useAuth } from '../../auth/AuthProvider';
import {
  animalRescueApi,
  type HybridProcurementResponse,
  type MissionCompleteResponse,
  type MissionDispatchResponse,
  type MissionLogisticsResponse,
  type MissionOutcome,
  type MissionStatus,
  type RequestStatus,
  type RescueAssignmentResponse,
  type RescueMission,
  type RescueRequest,
  type RescueTeam,
  type ResourceRequirement,
  type TeamStatus,
  type TeamType,
  type UrgencyLevel,
} from '../../api/animal-rescue';
import {
  MISSION_STEPS,
  SAMPLE_RESCUE_PHOTOS,
  detectMedicalAlert,
  extractErrorInfo,
  formatDateTime,
  formatEnumLabel,
  isHighRiskUrgency,
  resolveAnimalPhoto,
  sanitizePhotoUrl,
  urgencyMeterScore,
} from './rescueVisuals';
import './animal-rescue.css';

type Tab = 'requests' | 'missions' | 'teams' | 'resources' | 'report';

type PageView =
  | null
  | { kind: 'request-create' }
  | { kind: 'request-edit'; item: RescueRequest }
  | { kind: 'request-detail'; item: RescueRequest }
  | { kind: 'mission-create'; presetRequestId?: number }
  | { kind: 'mission-edit'; item: RescueMission }
  | { kind: 'mission-workspace'; missionId: number }
  | { kind: 'team-create' }
  | { kind: 'team-edit'; item: RescueTeam }
  | { kind: 'resource-create' }
  | { kind: 'resource-edit'; item: ResourceRequirement };

type ConfirmState = {
  title: string;
  message: string;
  onConfirm: () => Promise<boolean>;
} | null;

type LightboxItem = {
  src: string;
  title: string;
  subtitle: string;
  urgencyLevel?: UrgencyLevel;
  score?: number | null;
  alertReasons?: string[];
  description?: string;
};

type MissionDiagnostic =
  | { kind: 'assignment'; data: RescueAssignmentResponse }
  | { kind: 'dispatch'; data: MissionDispatchResponse }
  | { kind: 'logistics'; title: string; data: MissionLogisticsResponse }
  | { kind: 'procurement'; data: HybridProcurementResponse }
  | { kind: 'complete'; data: MissionCompleteResponse }
  | { kind: 'error'; title: string; message: string; status: number | null; tip: string | null };

const requestStatuses: RequestStatus[] = ['PENDING', 'MISSION_CREATED', 'CLOSED', 'DISCARDED'];
const missionStatuses: MissionStatus[] = ['PROPOSED', 'ASSIGNED', 'ON_SITE', 'COMPLETED'];
const urgencyLevels: UrgencyLevel[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const missionOutcomes: MissionOutcome[] = [
  'ANIMAL_SECURED',
  'REFERRED_TO_VET',
  'TRANSFERRED_TO_SHELTER',
  'ANIMAL_NOT_FOUND',
];
const teamTypes: TeamType[] = ['VET', 'ASSOCIATION', 'VOLUNTEER'];

function text(data: FormData, key: string) {
  return String(data.get(key) ?? '').trim();
}

function nullableText(data: FormData, key: string) {
  return text(data, key) || null;
}

function nullableNumber(data: FormData, key: string) {
  const value = text(data, key);
  return value ? Number(value) : null;
}

function requestInput(data: FormData) {
  return {
    animalId: nullableNumber(data, 'animalId'),
    animalType: text(data, 'animalType'),
    reporterName: text(data, 'reporterName'),
    reporterPhone: nullableText(data, 'reporterPhone'),
    description: text(data, 'description'),
    photoUrl: nullableText(data, 'photoUrl'),
    locationAddress: text(data, 'locationAddress'),
    urgencyLevel: text(data, 'urgencyLevel') as UrgencyLevel,
  };
}

function scrollTopSmooth() {
  try {
    if (typeof window !== 'undefined' && typeof window.scrollTo === 'function') {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  } catch {
    // ignore in non-browser test environments
  }
}

function StatusBadgePill({ value }: { value: string }) {
  const tone =
    value === 'CRITICAL'
    || value === 'HIGH'
    || value === 'REJECTED'
    || value === 'DISCARDED'
    || value === 'ANIMAL_NOT_FOUND'
    || value === 'OFF_DUTY'
      ? 'status-danger'
      : value === 'PENDING'
        || value === 'PROPOSED'
        || value === 'REQUESTED'
        || value === 'REFERRED_TO_VET'
        || value === 'ON_MISSION'
        ? 'status-warn'
        : value === 'COMPLETED'
          || value === 'ALLOCATED'
          || value === 'AVAILABLE'
          || value === 'ANIMAL_SECURED'
          || value === 'LOW'
          ? 'status-ok'
          : 'status-neutral';

  return (
    <span className={`status-badge ${tone}`}>
      {(value === 'CRITICAL' || value === 'HIGH' || value === 'REJECTED') && (
        <span className="pulse-dot" aria-hidden="true" />
      )}
      {formatEnumLabel(value)}
    </span>
  );
}

function AlertErrorBox({
  error,
  onDismiss,
  onRetry,
}: {
  error: unknown;
  onDismiss?: () => void;
  onRetry?: () => void;
}) {
  const info = extractErrorInfo(error);
  return (
    <div className="rescue-alert-panel rescue-alert-panel--error" role="alert">
      <div className="rescue-alert-panel__icon" aria-hidden="true">
        <ShieldAlert size={22} />
      </div>
      <div className="rescue-alert-panel__body">
        <div className="rescue-alert-panel__head">
          <strong>{info.title}</strong>
          {info.status !== null && (
            <span className="rescue-http-chip">HTTP {info.status}</span>
          )}
        </div>
        <p>{info.message}</p>
        {info.fields.length > 0 && (
          <ul className="rescue-error-fields">
            {info.fields.map(([field, msg]) => (
              <li key={field}>
                <code>{field}</code>: {msg}
              </li>
            ))}
          </ul>
        )}
        {info.tip && <p className="rescue-alert-panel__tip">{info.tip}</p>}
      </div>
      <div className="rescue-alert-panel__actions">
        {onRetry && (
          <button type="button" className="btn secondary" onClick={onRetry}>
            <RefreshCw size={15} /> Retry
          </button>
        )}
        {onDismiss && (
          <button
            type="button"
            className="rescue-icon-btn"
            onClick={onDismiss}
            aria-label="Dismiss error"
          >
            <X size={18} />
          </button>
        )}
      </div>
    </div>
  );
}

function QueryState({
  loading,
  error,
  onRetry,
}: {
  loading: boolean;
  error: unknown;
  onRetry?: () => void;
}) {
  if (loading) {
    return (
      <div className="rescue-loading" role="status">
        <RefreshCw size={18} className="spin" aria-hidden="true" />
        <span>Loading rescue telemetry and live records...</span>
      </div>
    );
  }
  if (error) {
    return <AlertErrorBox error={error} onRetry={onRetry} />;
  }
  return null;
}

function Field({
  label: fieldLabel,
  children,
}: {
  label: string;
  children: ReactNode;
}) {
  return (
    <label className="form-field">
      <span>{fieldLabel}</span>
      {children}
    </label>
  );
}

function SubPageShell({
  breadcrumb,
  title,
  subtitle,
  backLabel,
  onBack,
  badge,
  children,
}: {
  breadcrumb: string;
  title: string;
  subtitle?: string;
  backLabel: string;
  onBack: () => void;
  badge?: ReactNode;
  children: ReactNode;
}) {
  return (
    <section className="rescue-subpage">
      <div className="rescue-subpage-bar">
        <button type="button" className="btn secondary rescue-back-btn" onClick={onBack}>
          <ArrowLeft size={16} aria-hidden="true" /> {backLabel}
        </button>
        <span className="rescue-breadcrumb">{breadcrumb}</span>
      </div>
      <div className="panel rescue-subpage-panel">
        <header className="rescue-subpage-header">
          <div>
            <h2>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          {badge}
        </header>
        {children}
      </div>
    </section>
  );
}

function RequestForm({
  initial,
  onSubmit,
  onCancel,
  submitting,
  submitLabel,
}: {
  initial?: RescueRequest;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onCancel?: () => void;
  submitting: boolean;
  submitLabel: string;
}) {
  const photoInputRef = useRef<HTMLInputElement>(null);
  const [selectedUrgency, setSelectedUrgency] = useState<UrgencyLevel>(
    initial?.urgencyLevel ?? 'MEDIUM',
  );
  const [previewUrl, setPreviewUrl] = useState<string>(initial?.photoUrl ?? '');
  const [previewBroken, setPreviewBroken] = useState(false);

  const safePreview = sanitizePhotoUrl(previewUrl);
  const urgencyIsHigh = isHighRiskUrgency(selectedUrgency);

  const pickPreset = (url: string) => {
    if (photoInputRef.current) {
      photoInputRef.current.value = url;
    }
    setPreviewUrl(url);
    setPreviewBroken(false);
  };

  return (
    <form
      className="rescue-form"
      onSubmit={onSubmit}
      onReset={() => {
        setSelectedUrgency(initial?.urgencyLevel ?? 'MEDIUM');
        setPreviewUrl(initial?.photoUrl ?? '');
        setPreviewBroken(false);
      }}
    >
      <div className="rescue-form-grid">
        <Field label="Animal type">
          <input
            name="animalType"
            required
            maxLength={100}
            placeholder="e.g. Dog, Cat, Bird"
            defaultValue={initial?.animalType ?? ''}
          />
        </Field>
        <Field label="Animal ID (optional)">
          <input
            name="animalId"
            type="number"
            min="1"
            placeholder="Known VetCare ID"
            defaultValue={initial?.animalId ?? ''}
          />
        </Field>
        <Field label="Your name">
          <input
            name="reporterName"
            required
            maxLength={150}
            placeholder="Reporter full name"
            defaultValue={initial?.reporterName ?? ''}
          />
        </Field>
        <Field label="Phone (optional)">
          <input
            name="reporterPhone"
            type="tel"
            placeholder="e.g. 21445566"
            defaultValue={initial?.reporterPhone ?? ''}
          />
        </Field>
        <Field label="Urgency">
          <select
            name="urgencyLevel"
            required
            className={urgencyIsHigh ? 'input-danger' : ''}
            value={selectedUrgency}
            onChange={(event) => setSelectedUrgency(event.target.value as UrgencyLevel)}
          >
            {urgencyLevels.map((level) => (
              <option key={level} value={level}>
                {formatEnumLabel(level)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Location">
          <input
            name="locationAddress"
            required
            maxLength={250}
            placeholder="Street, park or city district"
            defaultValue={initial?.locationAddress ?? ''}
          />
        </Field>
        <Field label="Photo URL (optional)">
          <input
            ref={photoInputRef}
            name="photoUrl"
            type="text"
            placeholder="https://... or choose a sample below"
            defaultValue={initial?.photoUrl ?? ''}
            onChange={(event) => {
              setPreviewUrl(event.target.value);
              setPreviewBroken(false);
            }}
          />
        </Field>
      </div>

      {urgencyIsHigh && (
        <div className="rescue-inline-alert" role="status">
          <AlertTriangle size={18} aria-hidden="true" />
          <span>
            <strong>
              {selectedUrgency === 'CRITICAL'
                ? 'Critical triage alert (score 100):'
                : 'High urgency (score 70):'}
            </strong>{' '}
            {selectedUrgency === 'CRITICAL'
              ? 'Dispatches closest VET unit immediately and flags red emergency priority.'
              : 'Prioritizes VET or Association responders over regular queues.'}
          </span>
        </div>
      )}

      <div className="rescue-photo-picker">
        <div className="rescue-photo-picker__header">
          <span>
            <Camera size={15} aria-hidden="true" /> Quick photo presets:
          </span>
          <div className="rescue-chip-row">
            {SAMPLE_RESCUE_PHOTOS.map((preset) => (
              <button
                key={preset.id}
                type="button"
                className={`rescue-chip ${previewUrl === preset.url ? 'active' : ''}`}
                onClick={() => pickPreset(preset.url)}
              >
                {preset.label}
              </button>
            ))}
            {previewUrl && (
              <button
                type="button"
                className="rescue-chip rescue-chip--clear"
                onClick={() => pickPreset('')}
              >
                Clear
              </button>
            )}
          </div>
        </div>
        {safePreview && (
          <div className={`rescue-photo-preview ${previewBroken ? 'broken' : ''}`}>
            {!previewBroken ? (
              <img
                src={safePreview}
                alt="Rescue report preview"
                onError={() => setPreviewBroken(true)}
              />
            ) : (
              <div className="rescue-broken-note">
                <AlertCircle size={18} aria-hidden="true" />
                <span>This image URL could not be loaded. Check the link or choose a preset.</span>
              </div>
            )}
          </div>
        )}
      </div>

      <Field label="What happened?">
        <textarea
          name="description"
          required
          maxLength={1000}
          rows={4}
          placeholder="Describe injuries, animal behavior, hazards and landmarks..."
          defaultValue={initial?.description ?? ''}
        />
      </Field>
      <div className="rescue-form-actions">
        <button
          className={`btn ${urgencyIsHigh ? 'rescue-btn-danger' : 'primary'}`}
          type="submit"
          disabled={submitting}
        >
          {submitLabel}
        </button>
        {onCancel && (
          <button type="button" className="btn secondary" onClick={onCancel} disabled={submitting}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}

function MissionForm({
  initial,
  requests,
  presetRequestId,
  onSubmit,
  onCancel,
  submitting,
  submitLabel,
}: {
  initial?: RescueMission;
  requests: RescueRequest[];
  presetRequestId?: number;
  onSubmit: (input: {
    requestId: number;
    missionCode: string;
    animalCondition: string | null;
  }) => void;
  onCancel: () => void;
  submitting: boolean;
  submitLabel: string;
}) {
  const selectableRequests = initial
    ? requests
    : requests.filter((request) => request.status === 'PENDING');
  const [selectedReqId, setSelectedReqId] = useState<string>(
    initial ? String(initial.requestId) : presetRequestId ? String(presetRequestId) : '',
  );
  const selectedRequest = requests.find((r) => String(r.id) === selectedReqId);

  return (
    <form
      className="rescue-form"
      onSubmit={(event) => {
        event.preventDefault();
        const data = new FormData(event.currentTarget);
        onSubmit({
          requestId: Number(data.get('requestId')),
          missionCode: text(data, 'missionCode'),
          animalCondition: nullableText(data, 'animalCondition'),
        });
      }}
    >
      {selectedRequest && (
        <div
          className={`rescue-selected-preview ${
            isHighRiskUrgency(selectedRequest.urgencyLevel) ? 'is-danger' : ''
          }`}
        >
          <img
            src={resolveAnimalPhoto(selectedRequest.photoUrl, selectedRequest.animalType, selectedRequest.id).src}
            alt={selectedRequest.animalType}
          />
          <div>
            <strong>
              {formatEnumLabel(selectedRequest.animalType)} · {selectedRequest.locationAddress}
            </strong>
            <p>{selectedRequest.description}</p>
            <StatusBadgePill value={selectedRequest.urgencyLevel} />
          </div>
        </div>
      )}

      <div className="rescue-form-grid">
        <Field label="Linked rescue request">
          <select
            name="requestId"
            required
            value={selectedReqId}
            onChange={(event) => setSelectedReqId(event.target.value)}
            disabled={Boolean(initial)}
          >
            <option value="" disabled>
              Select a request
            </option>
            {selectableRequests.map((request) => (
              <option value={request.id} key={request.id}>
                {formatEnumLabel(request.animalType)} ({request.urgencyLevel}) ·{' '}
                {request.locationAddress}
              </option>
            ))}
          </select>
          {initial && <input type="hidden" name="requestId" value={initial.requestId} />}
        </Field>
        <Field label="Mission code">
          <input
            name="missionCode"
            required
            maxLength={80}
            placeholder="RES-2026-005"
            defaultValue={initial?.missionCode ?? ''}
          />
        </Field>
      </div>
      <Field label="Animal condition (optional)">
        <textarea
          name="animalCondition"
          rows={3}
          placeholder="Clinical condition, trauma, allergies or field context..."
          defaultValue={initial?.animalCondition ?? ''}
        />
      </Field>
      {!initial && selectableRequests.length === 0 && (
        <div className="rescue-inline-alert" role="status">
          <AlertTriangle size={18} aria-hidden="true" />
          <span>No pending requests available. Create a pending rescue request first.</span>
        </div>
      )}
      <div className="rescue-form-actions">
        <button
          className="btn primary"
          type="submit"
          disabled={submitting || (!initial && selectableRequests.length === 0)}
        >
          {submitLabel}
        </button>
        <button type="button" className="btn secondary" onClick={onCancel} disabled={submitting}>
          Cancel
        </button>
      </div>
    </form>
  );
}

function TeamForm({
  initial,
  onSubmit,
  onCancel,
  submitting,
}: {
  initial?: RescueTeam;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onCancel?: () => void;
  submitting: boolean;
}) {
  return (
    <form className="rescue-form" onSubmit={onSubmit}>
      <div className="rescue-form-grid">
        <Field label="Team name">
          <input name="name" required maxLength={120} defaultValue={initial?.name ?? ''} />
        </Field>
        <Field label="Team type">
          <select name="type" defaultValue={initial?.type ?? 'VOLUNTEER'}>
            {teamTypes.map((type) => (
              <option key={type} value={type}>
                {formatEnumLabel(type)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Base zone">
          <input name="baseZone" required defaultValue={initial?.baseZone ?? ''} />
        </Field>
        <Field label="Rating (0-5)">
          <input
            name="rating"
            type="number"
            min="0"
            max="5"
            step="0.1"
            defaultValue={initial?.rating ?? ''}
          />
        </Field>
      </div>
      <Field label="Description">
        <textarea name="description" rows={3} defaultValue={initial?.description ?? ''} />
      </Field>
      <div className="rescue-form-actions">
        <button className="btn primary" type="submit" disabled={submitting}>
          {initial ? 'Save team changes' : 'Create team'}
        </button>
        {onCancel && (
          <button type="button" className="btn secondary" onClick={onCancel} disabled={submitting}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}

function ResourceForm({
  initial,
  missions,
  onSubmit,
  onCancel,
  submitting,
}: {
  initial?: ResourceRequirement;
  missions: RescueMission[];
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onCancel?: () => void;
  submitting: boolean;
}) {
  return (
    <form className="rescue-form" onSubmit={onSubmit}>
      <div className="rescue-form-grid">
        <Field label="Mission">
          <select name="missionId" required defaultValue={initial?.missionId ?? ''}>
            <option value="" disabled>
              Select a mission
            </option>
            {missions.map((mission) => (
              <option key={mission.id} value={mission.id}>
                {mission.missionCode} ({formatEnumLabel(mission.status)})
              </option>
            ))}
          </select>
        </Field>
        <Field label="Resource item">
          <input
            name="itemName"
            required
            placeholder="e.g. Transport cage, First aid kit"
            defaultValue={initial?.itemName ?? ''}
          />
        </Field>
        <Field label="Quantity">
          <input
            name="quantity"
            type="number"
            min="1"
            required
            defaultValue={initial?.quantity ?? 1}
          />
        </Field>
      </div>
      <div className="rescue-form-actions">
        <button
          className="btn primary"
          type="submit"
          disabled={submitting || missions.length === 0}
        >
          {initial ? 'Save resource changes' : 'Add resource'}
        </button>
        {onCancel && (
          <button type="button" className="btn secondary" onClick={onCancel} disabled={submitting}>
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}

export default function AnimalRescuePage() {
  const auth = useAuth();
  const canManage = auth.hasRole('RESCUE_SERVICE', 'ADMIN');
  const canReport = auth.hasRole('USER', 'RESCUE_SERVICE', 'ADMIN');
  const [tab, setTab] = useState<Tab>(canManage ? 'requests' : 'missions');
  const [view, setView] = useState<PageView>(null);
  const [confirmState, setConfirmState] = useState<ConfirmState>(null);
  const [requestStatus, setRequestStatus] = useState<RequestStatus | ''>('');
  const [missionStatus, setMissionStatus] = useState<MissionStatus | ''>('');
  const [teamStatusFilter, setTeamStatusFilter] = useState<TeamStatus | ''>('');
  const [searchQuery, setSearchQuery] = useState('');
  const [highRiskOnly, setHighRiskOnly] = useState(false);
  const [actionError, setActionError] = useState<unknown>(null);
  const [feedback, setFeedback] = useState('');
  const [lightbox, setLightbox] = useState<LightboxItem | null>(null);
  const [missionDiagnostics, setMissionDiagnostics] = useState<Record<number, MissionDiagnostic>>({});
  const queryClient = useQueryClient();

  const requests = useQuery<RescueRequest[]>({
    queryKey: ['animal-rescue', 'requests', requestStatus],
    queryFn: () => animalRescueApi.listRequests(requestStatus || undefined),
    enabled: canManage,
  });
  const missions = useQuery<RescueMission[]>({
    queryKey: ['animal-rescue', 'missions', missionStatus],
    queryFn: () => animalRescueApi.listMissions(missionStatus || undefined),
  });
  const teams = useQuery<RescueTeam[]>({
    queryKey: ['animal-rescue', 'teams'],
    queryFn: () => animalRescueApi.listTeams(),
    enabled: canManage,
  });
  const resources = useQuery<ResourceRequirement[]>({
    queryKey: ['animal-rescue', 'resources'],
    queryFn: () => animalRescueApi.listResources(),
    enabled: canManage,
  });

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        if (confirmState) setConfirmState(null);
        else if (lightbox) setLightbox(null);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [lightbox, confirmState]);

  const openSubPage = (nextView: PageView) => {
    setActionError(null);
    setView(nextView);
    scrollTopSmooth();
  };

  const switchTab = (nextTab: Tab) => {
    setView(null);
    setTab(nextTab);
  };

  const action = useMutation({
    mutationFn: (operation: () => Promise<unknown>) => operation(),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['animal-rescue'] });
    },
    onError: (error: unknown) => {
      setActionError(error);
    },
  });

  const perform = async <T,>(
    operation: () => Promise<T>,
    success: string,
    onResult?: (data: T) => void,
  ): Promise<boolean> => {
    setActionError(null);
    setFeedback('');
    try {
      const result = await action.mutateAsync(operation);
      onResult?.(result as T);
      setFeedback(success);
      return true;
    } catch {
      return false;
    }
  };

  const requestList = useMemo<RescueRequest[]>(() => requests.data ?? [], [requests.data]);
  const missionList = useMemo<RescueMission[]>(() => missions.data ?? [], [missions.data]);
  const teamList = useMemo<RescueTeam[]>(() => teams.data ?? [], [teams.data]);
  const resourceList = useMemo<ResourceRequirement[]>(() => resources.data ?? [], [resources.data]);

  const requestsById = useMemo(() => {
    const map = new Map<number, RescueRequest>();
    for (const item of requestList) {
      map.set(item.id, item);
    }
    return map;
  }, [requestList]);

  const teamsById = useMemo(() => {
    const map = new Map<number, RescueTeam>();
    for (const team of teamList) {
      map.set(team.id, team);
    }
    return map;
  }, [teamList]);

  const missionsById = useMemo(() => {
    const map = new Map<number, RescueMission>();
    for (const mission of missionList) {
      map.set(mission.id, mission);
    }
    return map;
  }, [missionList]);

  const urgentRequestsCount = useMemo(
    () =>
      requestList.filter(
        (item: RescueRequest) =>
          item.status !== 'CLOSED'
          && item.status !== 'DISCARDED'
          && isHighRiskUrgency(item.urgencyLevel),
      ).length,
    [requestList],
  );

  const pendingRequestsCount = useMemo(
    () => requestList.filter((item: RescueRequest) => item.status === 'PENDING').length,
    [requestList],
  );

  const activeMissionsCount = useMemo(
    () => missionList.filter((item: RescueMission) => item.status !== 'COMPLETED').length,
    [missionList],
  );

  const alertedMissionsCount = useMemo(
    () =>
      missionList.filter((mission: RescueMission) => {
        const linkedReq = requestsById.get(mission.requestId);
        return detectMedicalAlert(
          mission.animalCondition,
          mission.outcome,
          linkedReq?.urgencyLevel,
          mission.status,
        ).flagged;
      }).length,
    [missionList, requestsById],
  );

  const rejectedResourcesCount = useMemo(
    () => resourceList.filter((item: ResourceRequirement) => item.status === 'REJECTED').length,
    [resourceList],
  );

  const availableTeamsCount = useMemo(
    () => teamList.filter((team: RescueTeam) => team.available).length,
    [teamList],
  );

  const totalIncidents = urgentRequestsCount + alertedMissionsCount + rejectedResourcesCount;
  const normalizedSearch = searchQuery.trim().toLowerCase();

  const filteredRequests = useMemo(() => {
    return requestList.filter((item: RescueRequest) => {
      if (highRiskOnly && !isHighRiskUrgency(item.urgencyLevel)) {
        return false;
      }
      if (!normalizedSearch) return true;
      return (
        item.animalType.toLowerCase().includes(normalizedSearch)
        || item.locationAddress.toLowerCase().includes(normalizedSearch)
        || item.reporterName.toLowerCase().includes(normalizedSearch)
        || item.description.toLowerCase().includes(normalizedSearch)
      );
    });
  }, [requestList, highRiskOnly, normalizedSearch]);

  const filteredMissions = useMemo(() => {
    return missionList.filter((mission: RescueMission) => {
      const linkedReq = requestsById.get(mission.requestId);
      const linkedTeam = mission.teamId ? teamsById.get(mission.teamId) : undefined;
      const alertInfo = detectMedicalAlert(
        mission.animalCondition,
        mission.outcome,
        linkedReq?.urgencyLevel,
        mission.status,
      );
      if (highRiskOnly && !alertInfo.flagged) {
        return false;
      }
      if (!normalizedSearch) return true;
      return (
        mission.missionCode.toLowerCase().includes(normalizedSearch)
        || (mission.animalCondition ?? '').toLowerCase().includes(normalizedSearch)
        || (linkedReq?.animalType ?? '').toLowerCase().includes(normalizedSearch)
        || (linkedReq?.locationAddress ?? '').toLowerCase().includes(normalizedSearch)
        || (linkedTeam?.name ?? '').toLowerCase().includes(normalizedSearch)
      );
    });
  }, [missionList, requestsById, teamsById, highRiskOnly, normalizedSearch]);

  const filteredTeams = useMemo(() => {
    return teamList.filter((team: RescueTeam) => {
      if (teamStatusFilter && team.status !== teamStatusFilter) return false;
      if (!normalizedSearch) return true;
      return (
        team.name.toLowerCase().includes(normalizedSearch)
        || team.baseZone.toLowerCase().includes(normalizedSearch)
        || team.type.toLowerCase().includes(normalizedSearch)
        || (team.description ?? '').toLowerCase().includes(normalizedSearch)
      );
    });
  }, [teamList, teamStatusFilter, normalizedSearch]);

  const filteredResources = useMemo(() => {
    return resourceList.filter((resource: ResourceRequirement) => {
      const missionCode = missionsById.get(resource.missionId)?.missionCode ?? '';
      if (highRiskOnly && resource.status !== 'REJECTED') return false;
      if (!normalizedSearch) return true;
      return (
        resource.itemName.toLowerCase().includes(normalizedSearch)
        || missionCode.toLowerCase().includes(normalizedSearch)
        || resource.status.toLowerCase().includes(normalizedSearch)
      );
    });
  }, [resourceList, missionsById, highRiskOnly, normalizedSearch]);

  const handleMissionAction = (
    missionId: number,
    operation: () => Promise<unknown>,
    success: string,
    kind:
      | 'assignment'
      | 'dispatch'
      | 'logistics'
      | 'sync'
      | 'procurement'
      | 'complete'
      | 'start',
  ) => {
    setActionError(null);
    setFeedback('');
    return action
      .mutateAsync(operation)
      .then((result: unknown) => {
        setFeedback(success);
        setMissionDiagnostics((prev) => {
          const next = { ...prev };
          if (kind === 'assignment') {
            next[missionId] = { kind: 'assignment', data: result as RescueAssignmentResponse };
          } else if (kind === 'dispatch') {
            next[missionId] = { kind: 'dispatch', data: result as MissionDispatchResponse };
          } else if (kind === 'logistics') {
            next[missionId] = {
              kind: 'logistics',
              title: 'Donation logistics request',
              data: result as MissionLogisticsResponse,
            };
          } else if (kind === 'sync') {
            next[missionId] = {
              kind: 'logistics',
              title: 'Synchronized with Donation',
              data: result as MissionLogisticsResponse,
            };
          } else if (kind === 'procurement') {
            next[missionId] = {
              kind: 'procurement',
              data: result as HybridProcurementResponse,
            };
          } else if (kind === 'complete') {
            next[missionId] = { kind: 'complete', data: result as MissionCompleteResponse };
          }
          return next;
        });
        return true;
      })
      .catch((error: unknown) => {
        const info = extractErrorInfo(error);
        setMissionDiagnostics((prev) => ({
          ...prev,
          [missionId]: {
            kind: 'error',
            title: info.title,
            message: info.message,
            status: info.status,
            tip: info.tip,
          },
        }));
        return false;
      });
  };

  const resetFilters = () => {
    setRequestStatus('');
    setMissionStatus('');
    setTeamStatusFilter('');
    setSearchQuery('');
    setHighRiskOnly(false);
  };

  const askDeleteRequest = (item: RescueRequest) => {
    setConfirmState({
      title: `Delete ${formatEnumLabel(item.animalType)} request?`,
      message: `Are you sure you want to remove this report at "${item.locationAddress}"? Note: requests linked to a mission cannot be deleted.`,
      onConfirm: async () => {
        const ok = await perform(
          () => animalRescueApi.deleteRequest(item.id),
          'Rescue request deleted.',
        );
        if (ok) setView(null);
        return ok;
      },
    });
  };

  const askDeleteMission = (mission: RescueMission) => {
    setConfirmState({
      title: `Delete mission ${mission.missionCode}?`,
      message: `Are you sure you want to delete mission ${mission.missionCode}? Ongoing missions (Assigned or On Site) cannot be deleted.`,
      onConfirm: async () => {
        const ok = await perform(
          () => animalRescueApi.deleteMission(mission.id),
          `Mission ${mission.missionCode} deleted.`,
        );
        if (ok) setView(null);
        return ok;
      },
    });
  };

  const askDeleteTeam = (team: RescueTeam) => {
    setConfirmState({
      title: `Delete team "${team.name}"?`,
      message: `Are you sure you want to remove ${team.name}? Teams assigned to missions cannot be deleted.`,
      onConfirm: async () => {
        const ok = await perform(
          () => animalRescueApi.deleteTeam(team.id),
          `Team ${team.name} deleted.`,
        );
        if (ok) setView(null);
        return ok;
      },
    });
  };

  const askDeleteResource = (resource: ResourceRequirement) => {
    setConfirmState({
      title: `Delete "${resource.itemName}"?`,
      message: `Remove ${resource.quantity}x ${resource.itemName} from supply requirements?`,
      onConfirm: async () => {
        const ok = await perform(
          () => animalRescueApi.deleteResource(resource.id),
          'Resource requirement deleted.',
        );
        if (ok) setView(null);
        return ok;
      },
    });
  };

  const tabs: { id: Tab; title: string; count?: number; alertCount?: number }[] = canManage
    ? [
        { id: 'requests', title: 'Requests', count: requests.data?.length, alertCount: urgentRequestsCount },
        { id: 'missions', title: 'Missions', count: missions.data?.length, alertCount: alertedMissionsCount },
        { id: 'teams', title: 'Teams', count: teams.data?.length },
        { id: 'resources', title: 'Resources', count: resources.data?.length, alertCount: rejectedResourcesCount },
      ]
    : [
        { id: 'missions', title: 'Missions', count: missions.data?.length, alertCount: alertedMissionsCount },
        { id: 'report', title: 'Report an animal' },
      ];

  const completedMissionsCount = missionList.filter((m: RescueMission) => m.status === 'COMPLETED').length;
  const readyForAdoptionCount = missionList.filter((m: RescueMission) => m.readyForAdoption === true).length;

  const workspaceMission =
    view?.kind === 'mission-workspace'
      ? missionList.find((m) => m.id === view.missionId) ?? null
      : null;

  return (
    <section className="module animal-rescue">
      <header className="module-head rescue-heading">
        <div>
          <span className="eyebrow">
            <Activity size={16} aria-hidden="true" /> PAWRADISE · ANIMAL RESCUE COMMAND
          </span>
          <h1>Help an animal in need</h1>
          <p>
            Track urgent field cases visually, detect medical risks in real time, and dispatch
            qualified teams from triage to safe recovery.
          </p>
        </div>
        <div className="rescue-header-badges">
          <span className={`rescue-role ${canManage ? 'rescue-role--staff' : ''}`}>
            {canManage
              ? 'Rescue team workspace'
              : canReport
                ? 'Community reporter'
                : 'Public view'}
          </span>
          {canManage && (
            <button
              type="button"
              className="btn primary rescue-quick-report-btn"
              onClick={() => {
                setTab('requests');
                openSubPage({ kind: 'request-create' });
              }}
            >
              <Plus size={16} aria-hidden="true" /> New request
            </button>
          )}
        </div>
      </header>

      {totalIncidents > 0 && !view && (
        <div
          className={`rescue-incident-banner ${highRiskOnly ? 'is-filtering' : ''}`}
          role="region"
          aria-label="Active rescue alerts"
        >
          <div className="rescue-incident-banner__left">
            <span className="rescue-incident-pulse" aria-hidden="true">
              <AlertTriangle size={20} />
            </span>
            <div>
              <strong>
                {totalIncidents} active high-risk or alert {totalIncidents > 1 ? 'signals' : 'signal'} detected
              </strong>
              <p>
                {urgentRequestsCount > 0 ? `${urgentRequestsCount} High/Critical request(s)` : ''}
                {urgentRequestsCount > 0 && alertedMissionsCount > 0 ? ' · ' : ''}
                {alertedMissionsCount > 0 ? `${alertedMissionsCount} flagged mission(s)` : ''}
                {rejectedResourcesCount > 0 ? ` · ${rejectedResourcesCount} rejected supply requirement(s)` : ''}
              </p>
            </div>
          </div>
          <div className="rescue-incident-banner__actions">
            <button
              type="button"
              className={`btn ${highRiskOnly ? 'secondary' : 'rescue-btn-danger'}`}
              onClick={() => {
                const next = !highRiskOnly;
                setHighRiskOnly(next);
                if (next) {
                  if (canManage && urgentRequestsCount === 0 && alertedMissionsCount > 0) {
                    setTab('missions');
                  } else if (canManage && urgentRequestsCount > 0 && tab !== 'requests' && tab !== 'missions') {
                    setTab('requests');
                  }
                }
              }}
            >
              <Filter size={15} />
              {highRiskOnly ? 'Show all cases' : 'Focus High & Critical'}
            </button>
          </div>
        </div>
      )}

      {!view && (
        <div className="rescue-kpi-grid" role="region" aria-label="Rescue statistics">
          {canManage ? (
            <>
              <button
                type="button"
                className={`rescue-kpi-card ${totalIncidents > 0 ? 'rescue-kpi-card--danger' : ''} ${highRiskOnly ? 'is-selected' : ''}`}
                onClick={() => setHighRiskOnly((prev) => !prev)}
              >
                <div className="rescue-kpi-top">
                  <span>Critical & High Risk</span>
                  <AlertTriangle size={18} aria-hidden="true" />
                </div>
                <strong>{urgentRequestsCount + alertedMissionsCount}</strong>
                <small>{highRiskOnly ? 'Filter active (click to clear)' : 'Click to isolate urgent cases'}</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card"
                onClick={() => {
                  switchTab('requests');
                  setRequestStatus('PENDING');
                  setHighRiskOnly(false);
                }}
              >
                <div className="rescue-kpi-top">
                  <span>Pending Triage</span>
                  <Clock size={18} aria-hidden="true" />
                </div>
                <strong>{pendingRequestsCount}</strong>
                <small>Awaiting mission conversion</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card"
                onClick={() => {
                  switchTab('missions');
                  setMissionStatus('');
                  setHighRiskOnly(false);
                }}
              >
                <div className="rescue-kpi-top">
                  <span>Active Missions</span>
                  <Activity size={18} aria-hidden="true" />
                </div>
                <strong>{activeMissionsCount}</strong>
                <small>{completedMissionsCount} completed overall</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card rescue-kpi-card--ok"
                onClick={() => {
                  switchTab('teams');
                  setTeamStatusFilter('AVAILABLE');
                }}
              >
                <div className="rescue-kpi-top">
                  <span>Available Units</span>
                  <Stethoscope size={18} aria-hidden="true" />
                </div>
                <strong>
                  {availableTeamsCount} / {teams.data?.length ?? 0}
                </strong>
                <small>Click to view field squads</small>
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                className={`rescue-kpi-card ${alertedMissionsCount > 0 ? 'rescue-kpi-card--danger' : ''}`}
                onClick={() => {
                  switchTab('missions');
                  setHighRiskOnly((prev) => !prev);
                }}
              >
                <div className="rescue-kpi-top">
                  <span>High-Risk Field Cases</span>
                  <AlertTriangle size={18} aria-hidden="true" />
                </div>
                <strong>{alertedMissionsCount}</strong>
                <small>Urgent rescues in progress</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card"
                onClick={() => {
                  switchTab('missions');
                  setMissionStatus('');
                  setHighRiskOnly(false);
                }}
              >
                <div className="rescue-kpi-top">
                  <span>Active Operations</span>
                  <Activity size={18} aria-hidden="true" />
                </div>
                <strong>{activeMissionsCount}</strong>
                <small>Live field deployments</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card rescue-kpi-card--ok"
                onClick={() => {
                  switchTab('missions');
                  setMissionStatus('COMPLETED');
                  setHighRiskOnly(false);
                }}
              >
                <div className="rescue-kpi-top">
                  <span>Rescued & Ready</span>
                  <Heart size={18} aria-hidden="true" />
                </div>
                <strong>{readyForAdoptionCount}</strong>
                <small>{completedMissionsCount} missions completed</small>
              </button>
              <button
                type="button"
                className="rescue-kpi-card rescue-kpi-card--cta"
                onClick={() => switchTab('report')}
              >
                <div className="rescue-kpi-top">
                  <span>See an animal at risk?</span>
                  <Camera size={18} aria-hidden="true" />
                </div>
                <strong>Send Alert</strong>
                <small>Report location & photo now</small>
              </button>
            </>
          )}
        </div>
      )}

      {!auth.ready && (
        <p className="rescue-note" role="status">
          Checking your sign-in...
        </p>
      )}
      {Boolean(actionError) && (
        <AlertErrorBox error={actionError} onDismiss={() => setActionError(null)} />
      )}
      {feedback && (
        <div className="rescue-success-banner" role="status">
          <CheckCircle2 size={19} aria-hidden="true" />
          <span>{feedback}</span>
          <button
            type="button"
            className="rescue-icon-btn"
            onClick={() => setFeedback('')}
            aria-label="Dismiss notification"
          >
            <X size={16} />
          </button>
        </div>
      )}

      <nav className="tabs rescue-tabs" aria-label="Animal Rescue sections">
        {tabs.map((item) => (
          <button
            type="button"
            key={item.id}
            className={tab === item.id && !view ? 'tab-active' : ''}
            aria-current={tab === item.id && !view ? 'page' : undefined}
            onClick={() => switchTab(item.id)}
          >
            {item.title}
            {item.count !== undefined && <span className="tab-count">{item.count}</span>}
            {item.alertCount !== undefined && item.alertCount > 0 && (
              <span className="tab-alert-pill" title={`${item.alertCount} alert(s)`}>
                {item.alertCount}
              </span>
            )}
          </button>
        ))}
        {canManage && canReport && (
          <button
            type="button"
            className={tab === 'report' && !view ? 'tab-active' : ''}
            aria-current={tab === 'report' && !view ? 'page' : undefined}
            onClick={() => switchTab('report')}
          >
            + Report an animal
          </button>
        )}
      </nav>

      {/* DEDICATED SUB-PAGES (Separate from cards/list view) */}
      {view?.kind === 'request-create' && canManage && (
        <SubPageShell
          breadcrumb="Animal Rescue / Requests / New Request"
          title="Create a rescue request"
          subtitle="Register a new animal report with urgency triage and photo attachment."
          backLabel="Back to Requests"
          onBack={() => openSubPage(null)}
        >
          <RequestForm
            submitting={action.isPending}
            submitLabel="Create request"
            onCancel={() => openSubPage(null)}
            onSubmit={(event) => {
              event.preventDefault();
              void perform(
                () => animalRescueApi.createRequest(requestInput(new FormData(event.currentTarget))),
                'Rescue request created.',
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
        </SubPageShell>
      )}

      {view?.kind === 'request-edit' && canManage && (
        <SubPageShell
          breadcrumb={`Animal Rescue / Requests / Edit ${formatEnumLabel(view.item.animalType)}`}
          title={`Edit ${formatEnumLabel(view.item.animalType)} request`}
          subtitle={`Location: ${view.item.locationAddress} · Reporter: ${view.item.reporterName}`}
          backLabel="Back to Requests"
          onBack={() => openSubPage(null)}
          badge={<StatusBadgePill value={view.item.urgencyLevel} />}
        >
          <div className="rescue-subpage-split">
            <div className="rescue-subpage-aside">
              <img
                src={resolveAnimalPhoto(view.item.photoUrl, view.item.animalType, view.item.id).src}
                alt={`${view.item.animalType} at ${view.item.locationAddress}`}
              />
              <div className="rescue-subpage-meta">
                <StatusBadgePill value={view.item.status} />
                <p>
                  Triage urgency score:{' '}
                  <strong>{urgencyMeterScore(view.item.urgencyLevel, view.item.urgencyScore)}/100</strong>
                </p>
                <p>Reported: {formatDateTime(view.item.reportedAt)}</p>
              </div>
              <div className="rescue-danger-zone">
                <h4>Danger zone</h4>
                <p>Delete this rescue request permanently if no mission is linked.</p>
                <button
                  type="button"
                  className="btn rescue-danger"
                  disabled={action.isPending}
                  onClick={() => askDeleteRequest(view.item)}
                >
                  <Trash2 size={15} aria-hidden="true" /> Delete request
                </button>
              </div>
            </div>
            <div>
              <RequestForm
                initial={view.item}
                submitting={action.isPending}
                submitLabel="Save changes"
                onCancel={() => openSubPage(null)}
                onSubmit={(event) => {
                  event.preventDefault();
                  void perform(
                    () =>
                      animalRescueApi.updateRequest(
                        view.item.id,
                        requestInput(new FormData(event.currentTarget)),
                      ),
                    'Request updated.',
                  ).then((ok) => {
                    if (ok) openSubPage(null);
                  });
                }}
              />
            </div>
          </div>
        </SubPageShell>
      )}

      {view?.kind === 'request-detail' && canManage && (
        <SubPageShell
          breadcrumb={`Animal Rescue / Requests / ${formatEnumLabel(view.item.animalType)}`}
          title={`${formatEnumLabel(view.item.animalType)} rescue report`}
          subtitle={view.item.locationAddress}
          backLabel="Back to Requests"
          onBack={() => openSubPage(null)}
          badge={<StatusBadgePill value={view.item.urgencyLevel} />}
        >
          <div className="rescue-subpage-split">
            <div className="rescue-subpage-aside">
              <img
                src={resolveAnimalPhoto(view.item.photoUrl, view.item.animalType, view.item.id).src}
                alt={`${view.item.animalType} at ${view.item.locationAddress}`}
              />
            </div>
            <div className="rescue-subpage-details">
              <div className="rescue-card-top">
                <StatusBadgePill value={view.item.status} />
                <span className="rescue-chip">
                  Score: {urgencyMeterScore(view.item.urgencyLevel, view.item.urgencyScore)}/100
                </span>
              </div>
              {isHighRiskUrgency(view.item.urgencyLevel) && view.item.status !== 'CLOSED' && (
                <div className="rescue-medical-alert" role="status">
                  <AlertTriangle size={18} aria-hidden="true" />
                  <span>
                    Urgent case: prioritize veterinary dispatch and continuous monitoring.
                  </span>
                </div>
              )}
              <p className="rescue-description">{view.item.description}</p>
              <dl className="rescue-facts">
                <div>
                  <dt>Reporter</dt>
                  <dd>{view.item.reporterName}</dd>
                </div>
                <div>
                  <dt>Phone</dt>
                  <dd>{view.item.reporterPhone || 'Not provided'}</dd>
                </div>
                <div>
                  <dt>Location</dt>
                  <dd>{view.item.locationAddress}</dd>
                </div>
                <div>
                  <dt>Reported at</dt>
                  <dd>{formatDateTime(view.item.reportedAt)}</dd>
                </div>
              </dl>
              <div className="rescue-form-actions">
                {view.item.status === 'PENDING' && (
                  <button
                    type="button"
                    className="btn primary"
                    onClick={() => {
                      setTab('missions');
                      openSubPage({ kind: 'mission-create', presetRequestId: view.item.id });
                    }}
                  >
                    <Plus size={16} aria-hidden="true" /> Convert to mission
                  </button>
                )}
                <button
                  type="button"
                  className="btn secondary"
                  onClick={() => openSubPage({ kind: 'request-edit', item: view.item })}
                >
                  <Pencil size={15} aria-hidden="true" /> Edit request
                </button>
                <button
                  type="button"
                  className="btn rescue-danger"
                  onClick={() => askDeleteRequest(view.item)}
                >
                  <Trash2 size={15} aria-hidden="true" /> Delete request
                </button>
              </div>
            </div>
          </div>
        </SubPageShell>
      )}

      {view?.kind === 'mission-create' && canManage && (
        <SubPageShell
          breadcrumb="Animal Rescue / Missions / New Mission"
          title="Create a rescue mission"
          subtitle="Link a pending rescue request to a new field mission code."
          backLabel="Back to Missions"
          onBack={() => openSubPage(null)}
        >
          <MissionForm
            requests={requestList}
            presetRequestId={view.presetRequestId}
            submitting={action.isPending}
            submitLabel="Create mission"
            onCancel={() => openSubPage(null)}
            onSubmit={(input) => {
              void perform(
                () => animalRescueApi.createMission(input),
                `Mission ${input.missionCode} created.`,
              ).then((ok) => {
                if (ok) {
                  setTab('missions');
                  openSubPage(null);
                }
              });
            }}
          />
        </SubPageShell>
      )}

      {view?.kind === 'mission-edit' && canManage && (
        <SubPageShell
          breadcrumb={`Animal Rescue / Missions / Edit ${view.item.missionCode}`}
          title={`Edit mission ${view.item.missionCode}`}
          subtitle="Update mission code or clinical observations."
          backLabel="Back to Missions"
          onBack={() => openSubPage(null)}
          badge={<StatusBadgePill value={view.item.status} />}
        >
          <MissionForm
            initial={view.item}
            requests={requestList}
            submitting={action.isPending}
            submitLabel="Save mission"
            onCancel={() => openSubPage(null)}
            onSubmit={(input) => {
              void perform(
                () => animalRescueApi.updateMission(view.item.id, input),
                `Mission ${input.missionCode} updated.`,
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
          <div className="rescue-danger-zone">
            <h4>Danger zone</h4>
            <p>Delete this mission (only allowed when Proposed or Completed).</p>
            <button
              type="button"
              className="btn rescue-danger"
              disabled={action.isPending}
              onClick={() => askDeleteMission(view.item)}
            >
              <Trash2 size={15} aria-hidden="true" /> Delete mission
            </button>
          </div>
        </SubPageShell>
      )}

      {view?.kind === 'mission-workspace' && canManage && workspaceMission && (
        <MissionWorkspacePage
          mission={workspaceMission}
          linkedRequest={requestsById.get(workspaceMission.requestId)}
          assignedTeam={workspaceMission.teamId ? teamsById.get(workspaceMission.teamId) : undefined}
          teams={teamList}
          diagnostic={missionDiagnostics[workspaceMission.id]}
          submitting={action.isPending}
          onBack={() => openSubPage(null)}
          onEdit={() => openSubPage({ kind: 'mission-edit', item: workspaceMission })}
          onDelete={() => askDeleteMission(workspaceMission)}
          onClearDiagnostic={() =>
            setMissionDiagnostics((prev) => {
              const copy = { ...prev };
              delete copy[workspaceMission.id];
              return copy;
            })
          }
          onMissionAction={handleMissionAction}
        />
      )}

      {view?.kind === 'team-create' && canManage && (
        <SubPageShell
          breadcrumb="Animal Rescue / Teams / Add Team"
          title="Register a rescue team"
          subtitle="Add a veterinary unit, association squad or volunteer team."
          backLabel="Back to Teams"
          onBack={() => openSubPage(null)}
        >
          <TeamForm
            submitting={action.isPending}
            onCancel={() => openSubPage(null)}
            onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void perform(
                () =>
                  animalRescueApi.createTeam({
                    name: text(data, 'name'),
                    type: text(data, 'type') as TeamType,
                    description: nullableText(data, 'description'),
                    baseZone: text(data, 'baseZone'),
                    rating: nullableNumber(data, 'rating'),
                  }),
                'Team added.',
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
        </SubPageShell>
      )}

      {view?.kind === 'team-edit' && canManage && (
        <SubPageShell
          breadcrumb={`Animal Rescue / Teams / Edit ${view.item.name}`}
          title={`Edit team: ${view.item.name}`}
          subtitle={`Zone: ${view.item.baseZone}`}
          backLabel="Back to Teams"
          onBack={() => openSubPage(null)}
          badge={<StatusBadgePill value={view.item.status} />}
        >
          <TeamForm
            initial={view.item}
            submitting={action.isPending}
            onCancel={() => openSubPage(null)}
            onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void perform(
                () =>
                  animalRescueApi.updateTeam(view.item.id, {
                    name: text(data, 'name'),
                    type: text(data, 'type') as TeamType,
                    description: nullableText(data, 'description'),
                    baseZone: text(data, 'baseZone'),
                    rating: nullableNumber(data, 'rating'),
                  }),
                'Team updated.',
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
          <div className="rescue-danger-zone">
            <h4>Danger zone</h4>
            <p>Delete this rescue squad if not attached to any active mission.</p>
            <button
              type="button"
              className="btn rescue-danger"
              disabled={action.isPending}
              onClick={() => askDeleteTeam(view.item)}
            >
              <Trash2 size={15} aria-hidden="true" /> Delete team
            </button>
          </div>
        </SubPageShell>
      )}

      {view?.kind === 'resource-create' && canManage && (
        <SubPageShell
          breadcrumb="Animal Rescue / Resources / Add Resource"
          title="Add resource requirement"
          subtitle="Track required medical supplies, cages or equipment for a mission."
          backLabel="Back to Resources"
          onBack={() => openSubPage(null)}
        >
          <ResourceForm
            missions={missionList}
            submitting={action.isPending}
            onCancel={() => openSubPage(null)}
            onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void perform(
                () =>
                  animalRescueApi.createResource({
                    missionId: Number(data.get('missionId')),
                    itemName: text(data, 'itemName'),
                    quantity: Number(data.get('quantity')),
                  }),
                'Resource requirement added.',
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
        </SubPageShell>
      )}

      {view?.kind === 'resource-edit' && canManage && (
        <SubPageShell
          breadcrumb={`Animal Rescue / Resources / Edit ${view.item.itemName}`}
          title={`Edit resource: ${view.item.itemName}`}
          backLabel="Back to Resources"
          onBack={() => openSubPage(null)}
          badge={<StatusBadgePill value={view.item.status} />}
        >
          <ResourceForm
            initial={view.item}
            missions={missionList}
            submitting={action.isPending}
            onCancel={() => openSubPage(null)}
            onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void perform(
                () =>
                  animalRescueApi.updateResource(view.item.id, {
                    missionId: Number(data.get('missionId')),
                    itemName: text(data, 'itemName'),
                    quantity: Number(data.get('quantity')),
                  }),
                'Resource requirement updated.',
              ).then((ok) => {
                if (ok) openSubPage(null);
              });
            }}
          />
          <div className="rescue-danger-zone">
            <h4>Danger zone</h4>
            <p>Remove this resource requirement permanently.</p>
            <button
              type="button"
              className="btn rescue-danger"
              disabled={action.isPending}
              onClick={() => askDeleteResource(view.item)}
            >
              <Trash2 size={15} aria-hidden="true" /> Delete resource
            </button>
          </div>
        </SubPageShell>
      )}

      {/* MAIN TAB LIST VIEWS (shown when view === null) */}
      {!view && tab !== 'report' && (
        <div className="rescue-toolbar">
          <label className="rescue-search-field">
            <Search size={16} aria-hidden="true" />
            <input
              type="search"
              placeholder="Search species, location, code, team..."
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
            />
          </label>
          <button
            type="button"
            className={`rescue-filter-toggle ${highRiskOnly ? 'active' : ''}`}
            onClick={() => setHighRiskOnly((prev) => !prev)}
          >
            <AlertTriangle size={15} aria-hidden="true" />
            <span>High & Critical alerts</span>
          </button>
          {(searchQuery || highRiskOnly || requestStatus || missionStatus || teamStatusFilter) && (
            <button type="button" className="btn secondary rescue-reset-btn" onClick={resetFilters}>
              Reset filters
            </button>
          )}
        </div>
      )}

      {!view && tab === 'requests' && canManage && (
        <section aria-labelledby="requests-title">
          <div className="rescue-section-heading">
            <div>
              <h2 id="requests-title">Rescue requests</h2>
              <p>Review incoming reports with animal photos and open dedicated pages to manage them.</p>
            </div>
            <div className="rescue-section-actions">
              <label className="rescue-filter">
                Filter by status
                <select
                  value={requestStatus}
                  onChange={(event) => setRequestStatus(event.target.value as RequestStatus | '')}
                >
                  <option value="">All statuses</option>
                  {requestStatuses.map((status) => (
                    <option key={status} value={status}>
                      {formatEnumLabel(status)}
                    </option>
                  ))}
                </select>
              </label>
              <button
                type="button"
                className="btn primary"
                onClick={() => openSubPage({ kind: 'request-create' })}
              >
                <Plus size={16} aria-hidden="true" /> Create request
              </button>
            </div>
          </div>
          <QueryState
            loading={requests.isLoading}
            error={requests.error}
            onRetry={() => void requests.refetch()}
          />
          {!requests.isLoading && filteredRequests.length === 0 && (
            <div className="panel rescue-empty">
              <p>No rescue requests match your active filters.</p>
              {(searchQuery || highRiskOnly || requestStatus) && (
                <button type="button" className="btn secondary" onClick={resetFilters}>
                  Clear filters
                </button>
              )}
            </div>
          )}
          <div className="rescue-card-grid">
            {filteredRequests.map((item: RescueRequest) => (
              <RequestCard
                key={item.id}
                item={item}
                canManage
                submitting={action.isPending}
                onOpenPhoto={(photoItem) => setLightbox(photoItem)}
                onOpenDetail={() => openSubPage({ kind: 'request-detail', item })}
                onOpenEdit={() => openSubPage({ kind: 'request-edit', item })}
                onConvertToMission={() => {
                  setTab('missions');
                  openSubPage({ kind: 'mission-create', presetRequestId: item.id });
                }}
                onDelete={() => askDeleteRequest(item)}
              />
            ))}
          </div>
        </section>
      )}

      {!view && tab === 'missions' && (
        <section aria-labelledby="missions-title">
          <div className="rescue-section-heading">
            <div>
              <h2 id="missions-title">Rescue missions</h2>
              <p>Live field pipeline with animal photos, VetCare risk alerts and quick CRUD actions.</p>
            </div>
            <div className="rescue-section-actions">
              <label className="rescue-filter">
                Filter by status
                <select
                  value={missionStatus}
                  onChange={(event) => setMissionStatus(event.target.value as MissionStatus | '')}
                >
                  <option value="">All statuses</option>
                  {missionStatuses.map((status) => (
                    <option key={status} value={status}>
                      {formatEnumLabel(status)}
                    </option>
                  ))}
                </select>
              </label>
              {canManage && (
                <button
                  type="button"
                  className="btn primary"
                  onClick={() => openSubPage({ kind: 'mission-create' })}
                >
                  <Plus size={16} aria-hidden="true" /> Create mission
                </button>
              )}
            </div>
          </div>
          <QueryState
            loading={missions.isLoading}
            error={missions.error}
            onRetry={() => void missions.refetch()}
          />
          {!missions.isLoading && filteredMissions.length === 0 && (
            <div className="panel rescue-empty">
              <p>No missions match this filter.</p>
              {(searchQuery || highRiskOnly || missionStatus) && (
                <button type="button" className="btn secondary" onClick={resetFilters}>
                  Clear filters
                </button>
              )}
            </div>
          )}
          <div className="rescue-card-grid">
            {filteredMissions.map((mission: RescueMission) => (
              <MissionCard
                key={mission.id}
                mission={mission}
                linkedRequest={requestsById.get(mission.requestId)}
                assignedTeam={mission.teamId ? teamsById.get(mission.teamId) : undefined}
                diagnostic={missionDiagnostics[mission.id]}
                onClearDiagnostic={() =>
                  setMissionDiagnostics((prev) => {
                    const copy = { ...prev };
                    delete copy[mission.id];
                    return copy;
                  })
                }
                onOpenPhoto={(photoItem) => setLightbox(photoItem)}
                onOpenWorkspace={() => openSubPage({ kind: 'mission-workspace', missionId: mission.id })}
                onOpenEdit={() => openSubPage({ kind: 'mission-edit', item: mission })}
                onDelete={() => askDeleteMission(mission)}
                canManage={canManage}
                submitting={action.isPending}
                onMissionAction={handleMissionAction}
              />
            ))}
          </div>
          {!canManage && !auth.authenticated && (
            <div className="panel rescue-callout">
              <h3>Need to report an animal?</h3>
              <p>
                Sign in with a Keycloak account that has the <code>USER</code> role to send a
                rescue request.
              </p>
              <button type="button" className="btn primary" onClick={auth.login}>
                Sign in to report
              </button>
            </div>
          )}
        </section>
      )}

      {!view && tab === 'report' && (
        <section className="panel rescue-report-panel" aria-labelledby="report-title">
          <h2 id="report-title">Report an animal that needs help</h2>
          <p>
            Share the animal type, photo, exact location and urgency so the rescue team can respond
            fast.
          </p>
          {canReport ? (
            <RequestForm
              submitting={action.isPending}
              submitLabel="Send rescue request"
              onSubmit={(event) => {
                event.preventDefault();
                const form = event.currentTarget;
                void perform(
                  () => animalRescueApi.createRequest(requestInput(new FormData(form))),
                  'Your rescue request was sent to the team.',
                ).then((saved) => {
                  if (saved) form.reset();
                });
              }}
            />
          ) : (
            <div className="rescue-callout">
              <p>
                You need a Keycloak account with the <code>USER</code> role to send a rescue
                request.
              </p>
              <button type="button" className="btn primary" onClick={auth.login}>
                Sign in
              </button>
            </div>
          )}
        </section>
      )}

      {!view && tab === 'teams' && canManage && (
        <TeamSection
          teams={filteredTeams}
          totalCount={teams.data?.length ?? 0}
          statusFilter={teamStatusFilter}
          onStatusFilter={setTeamStatusFilter}
          loading={teams.isLoading}
          error={teams.error}
          submitting={action.isPending}
          onRetry={() => void teams.refetch()}
          onOpenCreate={() => openSubPage({ kind: 'team-create' })}
          onOpenEdit={(team) => openSubPage({ kind: 'team-edit', item: team })}
          onDelete={askDeleteTeam}
        />
      )}

      {!view && tab === 'resources' && canManage && (
        <ResourceSection
          resources={filteredResources}
          missionsById={missionsById}
          loading={resources.isLoading}
          error={resources.error}
          submitting={action.isPending}
          onRetry={() => void resources.refetch()}
          onOpenCreate={() => openSubPage({ kind: 'resource-create' })}
          onOpenEdit={(resource) => openSubPage({ kind: 'resource-edit', item: resource })}
          onDelete={askDeleteResource}
        />
      )}

      {confirmState && (
        <div
          className="rescue-lightbox"
          role="dialog"
          aria-modal="true"
          aria-label={confirmState.title}
          onClick={() => setConfirmState(null)}
        >
          <div className="rescue-confirm-dialog" onClick={(e) => e.stopPropagation()}>
            <div className="rescue-alert-panel__icon" aria-hidden="true">
              <AlertTriangle size={22} />
            </div>
            <h3>{confirmState.title}</h3>
            <p>{confirmState.message}</p>
            <div className="rescue-form-actions">
              <button
                type="button"
                className="btn rescue-btn-danger"
                disabled={action.isPending}
                onClick={() => {
                  void confirmState.onConfirm().then(() => setConfirmState(null));
                }}
              >
                <Trash2 size={15} aria-hidden="true" /> Confirm delete
              </button>
              <button
                type="button"
                className="btn secondary"
                disabled={action.isPending}
                onClick={() => setConfirmState(null)}
              >
                Cancel
              </button>
            </div>
          </div>
        </div>
      )}

      {lightbox && (
        <div
          className="rescue-lightbox"
          role="dialog"
          aria-modal="true"
          aria-label={lightbox.title}
          onClick={() => setLightbox(null)}
        >
          <div className="rescue-lightbox__dialog" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              className="rescue-lightbox__close"
              onClick={() => setLightbox(null)}
              aria-label="Close photo"
            >
              <X size={20} />
            </button>
            <img src={lightbox.src} alt={lightbox.title} />
            <div className="rescue-lightbox__meta">
              <div className="rescue-title-row">
                <h3>{lightbox.title}</h3>
                {lightbox.urgencyLevel && <StatusBadgePill value={lightbox.urgencyLevel} />}
              </div>
              <p className="rescue-location">
                <MapPin size={15} aria-hidden="true" /> {lightbox.subtitle}
              </p>
              {lightbox.description && <p>{lightbox.description}</p>}
              {lightbox.score !== undefined && lightbox.score !== null && (
                <div className="rescue-score-line">
                  <span>Triage urgency score: {lightbox.score}/100</span>
                </div>
              )}
              {lightbox.alertReasons && lightbox.alertReasons.length > 0 && (
                <div className="rescue-medical-alert">
                  <AlertTriangle size={18} aria-hidden="true" />
                  <div>
                    <strong>Active warning flags</strong>
                    <ul>
                      {lightbox.alertReasons.map((reason) => (
                        <li key={reason}>{reason}</li>
                      ))}
                    </ul>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </section>
  );
}

function RequestCard({
  item,
  canManage,
  submitting,
  onOpenPhoto,
  onOpenDetail,
  onOpenEdit,
  onConvertToMission,
  onDelete,
}: {
  item: RescueRequest;
  canManage: boolean;
  submitting: boolean;
  onOpenPhoto: (item: LightboxItem) => void;
  onOpenDetail: () => void;
  onOpenEdit: () => void;
  onConvertToMission: () => void;
  onDelete: () => void;
}) {
  const [imgBroken, setImgBroken] = useState(false);
  const photo = resolveAnimalPhoto(item.photoUrl, item.animalType, item.id);
  const activeHighRisk =
    item.status !== 'CLOSED'
    && item.status !== 'DISCARDED'
    && isHighRiskUrgency(item.urgencyLevel);
  const isCritical = item.urgencyLevel === 'CRITICAL';
  const score = urgencyMeterScore(item.urgencyLevel, item.urgencyScore);
  const activeSrc = imgBroken
    ? resolveAnimalPhoto(null, item.animalType, item.id).src
    : photo.src;

  const cardToneClass = activeHighRisk
    ? isCritical
      ? 'rescue-card--critical'
      : 'rescue-card--high'
    : '';

  return (
    <article className={`rescue-card ${cardToneClass}`}>
      <div className="rescue-photo-stage">
        <img
          src={activeSrc}
          alt={`${item.animalType} at ${item.locationAddress}`}
          onError={() => setImgBroken(true)}
          onClick={() =>
            onOpenPhoto({
              src: activeSrc,
              title: `${formatEnumLabel(item.animalType)} Rescue Report`,
              subtitle: item.locationAddress,
              urgencyLevel: item.urgencyLevel,
              score,
              description: item.description,
              alertReasons: activeHighRisk
                ? [
                    isCritical
                      ? 'Critical priority report awaiting immediate response'
                      : 'High-risk animal condition reported',
                  ]
                : [],
            })
          }
        />
        <div className="rescue-photo-overlay-top">
          {activeHighRisk ? (
            <span className="rescue-danger-ribbon">
              <span className="pulse-dot" aria-hidden="true" />
              {item.urgencyLevel} RISK · {score}/100
            </span>
          ) : (
            <span className="rescue-species-pill">{formatEnumLabel(item.animalType)}</span>
          )}
          <StatusBadgePill value={item.status} />
        </div>
        <button
          type="button"
          className="rescue-zoom-btn"
          onClick={() =>
            onOpenPhoto({
              src: activeSrc,
              title: `${formatEnumLabel(item.animalType)} Rescue Report`,
              subtitle: item.locationAddress,
              urgencyLevel: item.urgencyLevel,
              score,
              description: item.description,
            })
          }
          aria-label={`Zoom photo for ${item.animalType} at ${item.locationAddress}`}
        >
          <Maximize2 size={14} aria-hidden="true" /> Zoom
        </button>
      </div>

      <div className="rescue-card-body">
        <div className="rescue-title-row">
          <h3>{formatEnumLabel(item.animalType)}</h3>
          <StatusBadgePill value={item.urgencyLevel} />
        </div>

        <p className="rescue-location">
          <MapPin size={15} aria-hidden="true" /> {item.locationAddress}
        </p>

        {imgBroken && (
          <div className="rescue-medical-alert" role="status">
            <AlertCircle size={17} aria-hidden="true" />
            <span>Custom photo link failed to load; showing species placeholder.</span>
          </div>
        )}

        <div className="rescue-urgency-meter" aria-label={`Urgency score ${score} out of 100`}>
          <div className="rescue-urgency-meter__head">
            <span>Triage score</span>
            <strong className={activeHighRisk ? 'text-danger' : ''}>{score}/100</strong>
          </div>
          <div className="rescue-urgency-meter__track">
            <span
              className={`score-${item.urgencyLevel.toLowerCase()}`}
              style={{ width: `${score}%` }}
            />
          </div>
        </div>

        <p className="rescue-description">{item.description}</p>

        <dl className="rescue-facts">
          <div>
            <dt>
              <User size={12} aria-hidden="true" /> Reported by
            </dt>
            <dd>{item.reporterName}</dd>
          </div>
          <div>
            <dt>
              <Phone size={12} aria-hidden="true" /> Phone
            </dt>
            <dd>{item.reporterPhone || 'Not provided'}</dd>
          </div>
          <div>
            <dt>
              <Clock size={12} aria-hidden="true" /> Reported
            </dt>
            <dd>{formatDateTime(item.reportedAt)}</dd>
          </div>
          <div>
            <dt>Source</dt>
            <dd>{item.sourceReportId ? 'Lost & Found sync' : 'Direct alert'}</dd>
          </div>
        </dl>

        {canManage && (
          <div className="rescue-management">
            <div className="rescue-action-row">
              {item.status === 'PENDING' && (
                <button
                  type="button"
                  className="btn primary"
                  disabled={submitting}
                  onClick={onConvertToMission}
                >
                  <Plus size={14} aria-hidden="true" /> Create mission
                </button>
              )}
              <button
                type="button"
                className="btn secondary"
                disabled={submitting}
                onClick={onOpenDetail}
              >
                <Eye size={14} aria-hidden="true" /> View
              </button>
              <button
                type="button"
                className="btn secondary"
                disabled={submitting}
                onClick={onOpenEdit}
              >
                <Pencil size={14} aria-hidden="true" /> Edit
              </button>
              <button
                type="button"
                className="btn rescue-danger"
                disabled={submitting}
                onClick={onDelete}
              >
                <Trash2 size={14} aria-hidden="true" /> Delete
              </button>
            </div>
          </div>
        )}
      </div>
    </article>
  );
}

function MissionDiagnosticPanel({
  diagnostic,
  onClose,
}: {
  diagnostic: MissionDiagnostic;
  onClose: () => void;
}) {
  if (diagnostic.kind === 'error') {
    return (
      <div className="rescue-medical-alert rescue-medical-alert--strong" role="alert">
        <ShieldAlert size={18} aria-hidden="true" />
        <div className="rescue-diag-content">
          <div className="rescue-title-row">
            <strong>{diagnostic.title}</strong>
            <button
              type="button"
              className="rescue-icon-btn"
              onClick={onClose}
              aria-label="Close diagnostic"
            >
              <X size={15} />
            </button>
          </div>
          <p>{diagnostic.message}</p>
          {diagnostic.tip && <small>{diagnostic.tip}</small>}
        </div>
      </div>
    );
  }

  if (diagnostic.kind === 'assignment') {
    const d = diagnostic.data;
    return (
      <div
        className={`rescue-diag-box ${d.medicalRisk ? 'rescue-diag-box--danger' : 'rescue-diag-box--ok'}`}
      >
        <div className="rescue-title-row">
          <strong>
            {d.medicalRisk ? (
              <>
                <AlertTriangle size={16} aria-hidden="true" /> VetCare Medical Risk Flagged
              </>
            ) : (
              <>
                <CheckCircle2 size={16} aria-hidden="true" /> Team Dispatched ({d.selectionStrategy})
              </>
            )}
          </strong>
          <button type="button" className="rescue-icon-btn" onClick={onClose} aria-label="Close">
            <X size={15} />
          </button>
        </div>
        <p>{d.decisionReason}</p>
        <div className="rescue-diag-chips">
          <span className="rescue-chip">Team: {d.assignedTeam?.name}</span>
          <span className="rescue-chip">VetCare: {d.vetCareChecked ? 'Verified' : 'No ID'}</span>
          {d.medicalRecord?.allergies && (
            <span className="rescue-chip rescue-chip--danger">
              Allergies: {d.medicalRecord.allergies}
            </span>
          )}
          {d.vaccinationStatus && !d.vaccinationStatus.upToDate && (
            <span className="rescue-chip rescue-chip--danger">Vaccines overdue</span>
          )}
        </div>
      </div>
    );
  }

  if (diagnostic.kind === 'dispatch') {
    const d = diagnostic.data;
    const isRisk = d.assignment?.medicalRisk;
    return (
      <div className={`rescue-diag-box ${isRisk ? 'rescue-diag-box--danger' : 'rescue-diag-box--ok'}`}>
        <div className="rescue-title-row">
          <strong>
            <Sparkles size={16} aria-hidden="true" /> Full Atomic Dispatch
          </strong>
          <button type="button" className="rescue-icon-btn" onClick={onClose} aria-label="Close">
            <X size={15} />
          </button>
        </div>
        <p>{d.dispatchSummary}</p>
        {d.logistics?.lowStockWarnings && d.logistics.lowStockWarnings.length > 0 && (
          <p className="text-danger">Low stock: {d.logistics.lowStockWarnings.join(', ')}</p>
        )}
      </div>
    );
  }

  if (diagnostic.kind === 'logistics') {
    const d = diagnostic.data;
    const hasLowStock = Boolean(d.lowStockWarnings && d.lowStockWarnings.length > 0);
    return (
      <div className={`rescue-diag-box ${hasLowStock ? 'rescue-diag-box--danger' : 'rescue-diag-box--ok'}`}>
        <div className="rescue-title-row">
          <strong>
            <Package size={16} aria-hidden="true" /> {diagnostic.title}
          </strong>
          <button type="button" className="rescue-icon-btn" onClick={onClose} aria-label="Close">
            <X size={15} />
          </button>
        </div>
        <p>
          Donation status: <strong>{d.donationRequestStatus || 'SUBMITTED'}</strong> · Priority:{' '}
          <strong>{d.computedPriority || 'STANDARD'}</strong>
        </p>
        {hasLowStock && (
          <p className="text-danger">Warnings: {d.lowStockWarnings?.join(' · ')}</p>
        )}
      </div>
    );
  }

  if (diagnostic.kind === 'procurement') {
    const d = diagnostic.data;
    return (
      <div className="rescue-diag-box rescue-diag-box--ok">
        <div className="rescue-title-row">
          <strong>
            <Package size={16} aria-hidden="true" /> Hybrid Donation + Marketplace
          </strong>
          <button type="button" className="rescue-icon-btn" onClick={onClose} aria-label="Close">
            <X size={15} />
          </button>
        </div>
        <p>{d.procurementSummary}</p>
        {d.marketplaceOrderId && (
          <div className="rescue-diag-chips">
            <span className="rescue-chip">Tracking: {d.marketplaceTrackingNumber || 'Generated'}</span>
            {d.marketplacePaymentStatus && (
              <span className="rescue-chip">Payment: {d.marketplacePaymentStatus}</span>
            )}
          </div>
        )}
      </div>
    );
  }

  const d = diagnostic.data;
  return (
    <div className="rescue-diag-box rescue-diag-box--ok">
      <div className="rescue-title-row">
        <strong>
          <CheckCircle2 size={16} aria-hidden="true" /> Mission Closed & Events Published
        </strong>
        <button type="button" className="rescue-icon-btn" onClick={onClose} aria-label="Close">
          <X size={15} />
        </button>
      </div>
      <p>{d.eventSummary}</p>
      <div className="rescue-diag-chips">
        <span className={`rescue-chip ${d.missionCompletedEventPublished ? '' : 'rescue-chip--danger'}`}>
          VetCare RabbitMQ: {d.missionCompletedEventPublished ? 'Published' : 'Skipped'}
        </span>
        <span className="rescue-chip">
          Adoption Event: {d.adoptionEventPublished ? 'Published' : 'Not requested'}
        </span>
      </div>
    </div>
  );
}

function MissionCard({
  mission,
  linkedRequest,
  assignedTeam,
  diagnostic,
  onClearDiagnostic,
  onOpenPhoto,
  onOpenWorkspace,
  onOpenEdit,
  onDelete,
  canManage,
  submitting,
  onMissionAction,
}: {
  mission: RescueMission;
  linkedRequest?: RescueRequest;
  assignedTeam?: RescueTeam;
  diagnostic?: MissionDiagnostic;
  onClearDiagnostic: () => void;
  onOpenPhoto: (item: LightboxItem) => void;
  onOpenWorkspace: () => void;
  onOpenEdit: () => void;
  onDelete: () => void;
  canManage: boolean;
  submitting: boolean;
  onMissionAction: (
    missionId: number,
    operation: () => Promise<unknown>,
    success: string,
    kind:
      | 'assignment'
      | 'dispatch'
      | 'logistics'
      | 'sync'
      | 'procurement'
      | 'complete'
      | 'start',
  ) => Promise<boolean>;
}) {
  const [imgBroken, setImgBroken] = useState(false);
  const canAssign = mission.status === 'PROPOSED';
  const canStart = mission.status === 'ASSIGNED';

  const alertInfo = detectMedicalAlert(
    mission.animalCondition,
    mission.outcome,
    linkedRequest?.urgencyLevel,
    mission.status,
  );
  const hasAnyRedFlag = alertInfo.flagged || diagnostic?.kind === 'error';

  const photo = resolveAnimalPhoto(
    linkedRequest?.photoUrl,
    linkedRequest?.animalType ?? (mission.id === 2 ? 'cat' : 'dog'),
    mission.id,
  );
  const activeSrc = imgBroken
    ? resolveAnimalPhoto(null, linkedRequest?.animalType ?? 'dog', mission.id).src
    : photo.src;

  const currentStepIndex = MISSION_STEPS.findIndex((step) => step.status === mission.status);

  return (
    <article className={`rescue-card ${hasAnyRedFlag ? 'rescue-card--danger' : ''}`}>
      <div className="rescue-photo-stage">
        <img
          src={activeSrc}
          alt={`Mission ${mission.missionCode}`}
          onError={() => setImgBroken(true)}
          onClick={() =>
            onOpenPhoto({
              src: activeSrc,
              title: `${mission.missionCode}${linkedRequest ? ` · ${formatEnumLabel(linkedRequest.animalType)}` : ''}`,
              subtitle: linkedRequest?.locationAddress ?? 'Active rescue mission',
              urgencyLevel: linkedRequest?.urgencyLevel,
              score: linkedRequest
                ? urgencyMeterScore(linkedRequest.urgencyLevel, linkedRequest.urgencyScore)
                : null,
              alertReasons: alertInfo.reasons,
              description: mission.animalCondition ?? linkedRequest?.description,
            })
          }
        />
        <div className="rescue-photo-overlay-top">
          {hasAnyRedFlag ? (
            <span className="rescue-danger-ribbon">
              <span className="pulse-dot" aria-hidden="true" />
              {linkedRequest?.urgencyLevel === 'CRITICAL'
                ? 'CRITICAL ALERT'
                : alertInfo.reasons[0] ?? 'HIGH RISK ALERT'}
            </span>
          ) : (
            <span className="rescue-species-pill">
              {linkedRequest ? formatEnumLabel(linkedRequest.animalType) : 'Field Mission'}
            </span>
          )}
          <StatusBadgePill value={mission.status} />
        </div>
        {mission.readyForAdoption === true && (
          <span className="rescue-adoption-ribbon">
            <Heart size={13} aria-hidden="true" /> Ready for adoption
          </span>
        )}
        <button
          type="button"
          className="rescue-zoom-btn"
          onClick={() =>
            onOpenPhoto({
              src: activeSrc,
              title: `${mission.missionCode}${linkedRequest ? ` · ${formatEnumLabel(linkedRequest.animalType)}` : ''}`,
              subtitle: linkedRequest?.locationAddress ?? 'Active rescue mission',
              urgencyLevel: linkedRequest?.urgencyLevel,
              score: linkedRequest
                ? urgencyMeterScore(linkedRequest.urgencyLevel, linkedRequest.urgencyScore)
                : null,
              alertReasons: alertInfo.reasons,
              description: mission.animalCondition ?? linkedRequest?.description,
            })
          }
          aria-label={`Zoom photo for ${mission.missionCode}`}
        >
          <Maximize2 size={14} aria-hidden="true" /> Zoom
        </button>
      </div>

      <div className="rescue-card-body">
        <div className="rescue-title-row">
          <h3>{mission.missionCode}</h3>
          {mission.outcome ? (
            <StatusBadgePill value={mission.outcome} />
          ) : (
            linkedRequest && <StatusBadgePill value={linkedRequest.urgencyLevel} />
          )}
        </div>

        {linkedRequest && (
          <p className="rescue-location">
            <MapPin size={15} aria-hidden="true" /> {linkedRequest.locationAddress}
          </p>
        )}

        <ol className="rescue-pipeline" aria-label="Mission progress">
          {MISSION_STEPS.map((step, index) => {
            const done = index < currentStepIndex || mission.status === 'COMPLETED';
            const current = index === currentStepIndex && mission.status !== 'COMPLETED';
            return (
              <li
                key={step.status}
                className={`${done ? 'done' : ''} ${current ? 'current' : ''} ${
                  current && hasAnyRedFlag ? 'danger' : ''
                }`}
              >
                <span className="pipeline-dot">{done ? '✓' : index + 1}</span>
                <span>{step.label}</span>
              </li>
            );
          })}
        </ol>

        {alertInfo.flagged && (
          <div className="rescue-medical-alert" role="status">
            <AlertTriangle size={18} aria-hidden="true" />
            <div>
              <strong>Attention required</strong>
              <ul>
                {alertInfo.reasons.map((reason) => (
                  <li key={reason}>{reason}</li>
                ))}
              </ul>
            </div>
          </div>
        )}

        {diagnostic && (
          <MissionDiagnosticPanel diagnostic={diagnostic} onClose={onClearDiagnostic} />
        )}

        <dl className="rescue-facts">
          <div>
            <dt>Animal</dt>
            <dd>{linkedRequest ? formatEnumLabel(linkedRequest.animalType) : 'Protected case'}</dd>
          </div>
          <div>
            <dt>Assigned team</dt>
            <dd>
              {assignedTeam
                ? `${assignedTeam.name} (${formatEnumLabel(assignedTeam.type)})`
                : mission.teamId
                  ? 'Assigned unit'
                  : 'Not assigned yet'}
            </dd>
          </div>
          <div>
            <dt>Created</dt>
            <dd>{formatDateTime(mission.createdAt)}</dd>
          </div>
          <div>
            <dt>{mission.completedAt ? 'Completed' : 'Started'}</dt>
            <dd>{formatDateTime(mission.completedAt ?? mission.startedAt)}</dd>
          </div>
          {mission.animalCondition && (
            <div className="rescue-fact-wide">
              <dt>Clinical & field notes</dt>
              <dd>{mission.animalCondition}</dd>
            </div>
          )}
        </dl>

        {canManage && (
          <div className="rescue-management">
            <div className="rescue-action-row">
              {canAssign && (
                <button
                  type="button"
                  className="btn primary"
                  disabled={submitting}
                  onClick={() => {
                    void onMissionAction(
                      mission.id,
                      () => animalRescueApi.smartAssign(mission.id),
                      'The best available team was assigned.',
                      'assignment',
                    );
                  }}
                >
                  <Sparkles size={14} aria-hidden="true" /> Smart assign
                </button>
              )}
              {canStart && (
                <button
                  type="button"
                  className="btn primary"
                  disabled={submitting}
                  onClick={() => {
                    void onMissionAction(
                      mission.id,
                      () => animalRescueApi.startMission(mission.id),
                      'Mission started.',
                      'start',
                    );
                  }}
                >
                  <ArrowRight size={14} aria-hidden="true" /> Start
                </button>
              )}
              <button
                type="button"
                className="btn secondary"
                disabled={submitting}
                onClick={onOpenWorkspace}
              >
                <Settings2 size={14} aria-hidden="true" /> Operations
              </button>
              <button
                type="button"
                className="btn secondary"
                disabled={submitting}
                onClick={onOpenEdit}
              >
                <Pencil size={14} aria-hidden="true" /> Edit
              </button>
              <button
                type="button"
                className="btn rescue-danger"
                disabled={submitting}
                onClick={onDelete}
              >
                <Trash2 size={14} aria-hidden="true" /> Delete
              </button>
            </div>
          </div>
        )}
        {!canManage && (
          <p className="rescue-note">
            For animal safety, mission dispatch controls are reserved for rescue staff.
          </p>
        )}
      </div>
    </article>
  );
}

function MissionWorkspacePage({
  mission,
  linkedRequest,
  assignedTeam,
  teams,
  diagnostic,
  submitting,
  onBack,
  onEdit,
  onDelete,
  onClearDiagnostic,
  onMissionAction,
}: {
  mission: RescueMission;
  linkedRequest?: RescueRequest;
  assignedTeam?: RescueTeam;
  teams: RescueTeam[];
  diagnostic?: MissionDiagnostic;
  submitting: boolean;
  onBack: () => void;
  onEdit: () => void;
  onDelete: () => void;
  onClearDiagnostic: () => void;
  onMissionAction: (
    missionId: number,
    operation: () => Promise<unknown>,
    success: string,
    kind:
      | 'assignment'
      | 'dispatch'
      | 'logistics'
      | 'sync'
      | 'procurement'
      | 'complete'
      | 'start',
  ) => Promise<boolean>;
}) {
  const availableTeams = teams.filter((team) => team.available);
  const canAssign = mission.status === 'PROPOSED';
  const canStart = mission.status === 'ASSIGNED';
  const canRequestResources = mission.teamId !== null && mission.status !== 'COMPLETED';
  const canComplete =
    mission.teamId !== null && (mission.status === 'ASSIGNED' || mission.status === 'ON_SITE');
  const alertInfo = detectMedicalAlert(
    mission.animalCondition,
    mission.outcome,
    linkedRequest?.urgencyLevel,
    mission.status,
  );

  return (
    <SubPageShell
      breadcrumb={`Animal Rescue / Missions / ${mission.missionCode} / Operations`}
      title={`Mission ${mission.missionCode} Operations`}
      subtitle={linkedRequest ? `${formatEnumLabel(linkedRequest.animalType)} · ${linkedRequest.locationAddress}` : undefined}
      backLabel="Back to Missions"
      onBack={onBack}
      badge={<StatusBadgePill value={mission.status} />}
    >
      <div className="rescue-subpage-split">
        <div className="rescue-subpage-aside">
          <img
            src={
              resolveAnimalPhoto(
                linkedRequest?.photoUrl,
                linkedRequest?.animalType ?? (mission.id === 2 ? 'cat' : 'dog'),
                mission.id,
              ).src
            }
            alt={`Mission ${mission.missionCode}`}
          />
          {alertInfo.flagged && (
            <div className="rescue-medical-alert" role="status">
              <AlertTriangle size={18} aria-hidden="true" />
              <div>
                <strong>Active warning flags</strong>
                <ul>
                  {alertInfo.reasons.map((reason) => (
                    <li key={reason}>{reason}</li>
                  ))}
                </ul>
              </div>
            </div>
          )}
          <dl className="rescue-facts">
            <div>
              <dt>Assigned squad</dt>
              <dd>{assignedTeam ? assignedTeam.name : 'Unassigned'}</dd>
            </div>
            <div>
              <dt>Outcome</dt>
              <dd>{mission.outcome ? formatEnumLabel(mission.outcome) : 'In progress'}</dd>
            </div>
          </dl>
          <div className="rescue-form-actions">
            <button type="button" className="btn secondary" onClick={onEdit}>
              <Pencil size={14} aria-hidden="true" /> Edit mission
            </button>
            <button type="button" className="btn rescue-danger" onClick={onDelete}>
              <Trash2 size={14} aria-hidden="true" /> Delete mission
            </button>
          </div>
        </div>

        <div className="rescue-workspace-panels">
          {diagnostic && (
            <MissionDiagnosticPanel diagnostic={diagnostic} onClose={onClearDiagnostic} />
          )}

          <div className="rescue-workspace-block">
            <h4>1. Dispatch & Intervention</h4>
            <div className="rescue-action-row">
              <button
                type="button"
                className="btn primary"
                disabled={submitting || !canAssign}
                onClick={() => {
                  void onMissionAction(
                    mission.id,
                    () => animalRescueApi.smartAssign(mission.id),
                    'Best available team assigned via VetCare screening.',
                    'assignment',
                  );
                }}
              >
                <Sparkles size={15} aria-hidden="true" /> Smart assign
              </button>
              <button
                type="button"
                className="btn secondary"
                disabled={submitting || !canAssign}
                onClick={() => {
                  void onMissionAction(
                    mission.id,
                    () => animalRescueApi.dispatch(mission.id, { items: [], note: null }),
                    'Atomic dispatch and safety kit request completed.',
                    'dispatch',
                  );
                }}
              >
                Dispatch with safety kit
              </button>
              <button
                type="button"
                className="btn secondary"
                disabled={submitting || !canStart}
                onClick={() => {
                  void onMissionAction(
                    mission.id,
                    () => animalRescueApi.startMission(mission.id),
                    'Mission moved to ON_SITE.',
                    'start',
                  );
                }}
              >
                <ArrowRight size={15} aria-hidden="true" /> Start mission
              </button>
            </div>
            <form
              className="rescue-inline-form"
              style={{ marginTop: 10 }}
              onSubmit={(event) => {
                event.preventDefault();
                const teamId = Number(new FormData(event.currentTarget).get('teamId'));
                void onMissionAction(
                  mission.id,
                  () => animalRescueApi.assignTeam(mission.id, teamId),
                  'Team manually assigned after VetCare check.',
                  'assignment',
                );
              }}
            >
              <select
                aria-label={`Team for ${mission.missionCode}`}
                name="teamId"
                required
                defaultValue=""
              >
                <option value="" disabled>
                  Choose available team
                </option>
                {availableTeams.map((team) => (
                  <option key={team.id} value={team.id}>
                    {team.name} · {formatEnumLabel(team.type)}
                  </option>
                ))}
              </select>
              <button
                type="submit"
                className="btn secondary"
                disabled={submitting || !canAssign || availableTeams.length === 0}
              >
                Manual assign
              </button>
            </form>
          </div>

          <div className="rescue-workspace-block">
            <h4>2. Logistics (Donation & Marketplace)</h4>
            {canRequestResources ? (
              <div className="rescue-logistics-grid">
                <form
                  className="rescue-form"
                  onSubmit={(event) => {
                    event.preventDefault();
                    const data = new FormData(event.currentTarget);
                    void onMissionAction(
                      mission.id,
                      () =>
                        animalRescueApi.requestResources(mission.id, {
                          items: [
                            {
                              itemName: text(data, 'itemName'),
                              quantity: Number(data.get('quantity')),
                            },
                          ],
                          note: nullableText(data, 'resourceNote'),
                        }),
                      'Resource request sent to Donation.',
                      'logistics',
                    );
                  }}
                >
                  <div className="rescue-form-grid">
                    <Field label="Donation resource">
                      <input name="itemName" required placeholder="e.g. Cage de transport" />
                    </Field>
                    <Field label="Quantity">
                      <input name="quantity" type="number" min="1" required defaultValue="1" />
                    </Field>
                  </div>
                  <Field label="Note (optional)">
                    <input name="resourceNote" />
                  </Field>
                  <button className="btn secondary" type="submit" disabled={submitting}>
                    Request from Donation
                  </button>
                </form>

                <form
                  className="rescue-form"
                  onSubmit={(event) => {
                    event.preventDefault();
                    const data = new FormData(event.currentTarget);
                    void onMissionAction(
                      mission.id,
                      () =>
                        animalRescueApi.procureResources(mission.id, {
                          items: [
                            {
                              itemName: text(data, 'procureItem'),
                              quantity: Number(data.get('procureQuantity')),
                            },
                          ],
                          paymentMethod: nullableText(data, 'paymentMethod'),
                          note: nullableText(data, 'procureNote'),
                        }),
                      'Hybrid procurement executed.',
                      'procurement',
                    );
                  }}
                >
                  <div className="rescue-form-grid">
                    <Field label="Hybrid resource">
                      <input name="procureItem" required placeholder="e.g. Croquettes chien" />
                    </Field>
                    <Field label="Quantity">
                      <input name="procureQuantity" type="number" min="1" required defaultValue="1" />
                    </Field>
                    <Field label="Payment">
                      <select name="paymentMethod" defaultValue="CASH_ON_DELIVERY">
                        <option value="CASH_ON_DELIVERY">Cash on delivery</option>
                        <option value="CARD_TEST">Test card</option>
                      </select>
                    </Field>
                  </div>
                  <Field label="Note (optional)">
                    <input name="procureNote" />
                  </Field>
                  <button className="btn secondary" type="submit" disabled={submitting}>
                    Procure Hybrid (Donation + Shop)
                  </button>
                </form>
              </div>
            ) : (
              <p className="rescue-note">
                Assign a team on an uncompleted mission to request supplies.
              </p>
            )}
            <button
              type="button"
              className="btn secondary"
              disabled={submitting}
              onClick={() => {
                void onMissionAction(
                  mission.id,
                  () => animalRescueApi.syncResources(mission.id),
                  'Resources synchronized with Donation.',
                  'sync',
                );
              }}
            >
              <RefreshCw size={14} aria-hidden="true" /> Sync resource status
            </button>
          </div>

          {canComplete && (
            <div className="rescue-workspace-block">
              <h4>3. Complete & Publish Events (RabbitMQ)</h4>
              <form
                className="rescue-form rescue-complete-form"
                onSubmit={(event) => {
                  event.preventDefault();
                  const data = new FormData(event.currentTarget);
                  void onMissionAction(
                    mission.id,
                    () =>
                      animalRescueApi.completeMission(mission.id, {
                        outcome: text(data, 'outcome') as MissionOutcome,
                        animalCondition: nullableText(data, 'completionCondition'),
                        readyForAdoption: data.get('readyForAdoption') === 'on',
                      }),
                    'Mission completed and events published.',
                    'complete',
                  );
                }}
              >
                <Field label="Outcome">
                  <select name="outcome" required defaultValue="">
                    <option value="" disabled>
                      Select outcome
                    </option>
                    {missionOutcomes.map((outcome) => (
                      <option value={outcome} key={outcome}>
                        {formatEnumLabel(outcome)}
                      </option>
                    ))}
                  </select>
                </Field>
                <Field label="Final animal condition">
                  <textarea name="completionCondition" rows={2} />
                </Field>
                <label className="check-field">
                  <input type="checkbox" name="readyForAdoption" /> Animal is ready for adoption
                </label>
                <button className="btn primary" type="submit" disabled={submitting}>
                  Save outcome & finish
                </button>
              </form>
            </div>
          )}
        </div>
      </div>
    </SubPageShell>
  );
}

function TeamSection({
  teams,
  totalCount,
  statusFilter,
  onStatusFilter,
  loading,
  error,
  submitting,
  onRetry,
  onOpenCreate,
  onOpenEdit,
  onDelete,
}: {
  teams: RescueTeam[];
  totalCount: number;
  statusFilter: TeamStatus | '';
  onStatusFilter: (value: TeamStatus | '') => void;
  loading: boolean;
  error: unknown;
  submitting: boolean;
  onRetry: () => void;
  onOpenCreate: () => void;
  onOpenEdit: (team: RescueTeam) => void;
  onDelete: (team: RescueTeam) => void;
}) {
  return (
    <section aria-labelledby="teams-title">
      <div className="rescue-section-heading">
        <div>
          <h2 id="teams-title">Rescue teams</h2>
          <p>Manage veterinary clinics, associations and volunteer responders ({totalCount} total).</p>
        </div>
        <div className="rescue-section-actions">
          <label className="rescue-filter">
            Availability
            <select
              value={statusFilter}
              onChange={(event) => onStatusFilter(event.target.value as TeamStatus | '')}
            >
              <option value="">All statuses</option>
              <option value="AVAILABLE">Available</option>
              <option value="ON_MISSION">On Mission</option>
              <option value="OFF_DUTY">Off Duty</option>
            </select>
          </label>
          <button type="button" className="btn primary" onClick={onOpenCreate}>
            <Plus size={16} aria-hidden="true" /> Add team
          </button>
        </div>
      </div>
      <QueryState loading={loading} error={error} onRetry={onRetry} />
      {teams.length === 0 && !loading && (
        <p className="panel rescue-empty">No teams match your current filter.</p>
      )}
      <div className="rescue-card-grid">
        {teams.map((team) => {
          const isUnavailable = team.status === 'OFF_DUTY';
          return (
            <article
              className={`rescue-card rescue-card--compact ${isUnavailable ? 'rescue-card--danger' : ''}`}
              key={team.id}
            >
              <div className="rescue-card-body">
                <div className="rescue-card-top">
                  <StatusBadgePill value={team.type} />
                  <StatusBadgePill value={team.status} />
                </div>
                <h3>{team.name}</h3>
                <p className="rescue-location">
                  <MapPin size={15} aria-hidden="true" /> {team.baseZone}
                </p>
                <p className="rescue-description">{team.description || 'No description provided.'}</p>
                <div className="rescue-team-rating">
                  <Star size={16} aria-hidden="true" />
                  <strong>{team.rating ?? 'N/A'}</strong>
                  <span>/ 5.0</span>
                  <span className={`rescue-chip ${team.available ? '' : 'rescue-chip--warn'}`}>
                    {team.available ? 'Ready for dispatch' : 'Busy / Unavailable'}
                  </span>
                </div>
                <div className="rescue-management">
                  <div className="rescue-action-row">
                    <button
                      type="button"
                      className="btn secondary"
                      disabled={submitting}
                      onClick={() => onOpenEdit(team)}
                    >
                      <Pencil size={14} aria-hidden="true" /> Edit
                    </button>
                    <button
                      type="button"
                      className="btn rescue-danger"
                      disabled={submitting}
                      onClick={() => onDelete(team)}
                    >
                      <Trash2 size={14} aria-hidden="true" /> Delete
                    </button>
                  </div>
                </div>
              </div>
            </article>
          );
        })}
      </div>
    </section>
  );
}

function ResourceSection({
  resources,
  missionsById,
  loading,
  error,
  submitting,
  onRetry,
  onOpenCreate,
  onOpenEdit,
  onDelete,
}: {
  resources: ResourceRequirement[];
  missionsById: Map<number, RescueMission>;
  loading: boolean;
  error: unknown;
  submitting: boolean;
  onRetry: () => void;
  onOpenCreate: () => void;
  onOpenEdit: (resource: ResourceRequirement) => void;
  onDelete: (resource: ResourceRequirement) => void;
}) {
  return (
    <section aria-labelledby="resources-title">
      <div className="rescue-section-heading">
        <div>
          <h2 id="resources-title">Resource requirements</h2>
          <p>Track supplies requested for each rescue mission and spot shortages in red.</p>
        </div>
        <div className="rescue-section-actions">
          <button type="button" className="btn primary" onClick={onOpenCreate}>
            <Plus size={16} aria-hidden="true" /> Add resource
          </button>
        </div>
      </div>
      <QueryState loading={loading} error={error} onRetry={onRetry} />
      {resources.length === 0 && !loading && (
        <p className="panel rescue-empty">No resource requirements have been recorded.</p>
      )}
      <div className="rescue-card-grid">
        {resources.map((resource) => {
          const rejected = resource.status === 'REJECTED';
          const linkedMission = missionsById.get(resource.missionId);
          return (
            <article
              className={`rescue-card rescue-card--compact ${rejected ? 'rescue-card--danger' : ''}`}
              key={resource.id}
            >
              <div className="rescue-card-body">
                <div className="rescue-card-top">
                  <span className="rescue-chip">
                    <Package size={13} aria-hidden="true" />{' '}
                    {linkedMission ? linkedMission.missionCode : 'Linked mission'}
                  </span>
                  <StatusBadgePill value={resource.status} />
                </div>
                <h3>{resource.itemName}</h3>
                {rejected && (
                  <div className="rescue-medical-alert" role="status">
                    <AlertTriangle size={16} aria-hidden="true" />
                    <span>Stock rejected by Donation. Use hybrid Marketplace procurement on mission.</span>
                  </div>
                )}
                <p className="rescue-note">
                  Quantity required: <strong>{resource.quantity}</strong>
                </p>
                {resource.externalRequestId && (
                  <p className="rescue-note">Donation sync active</p>
                )}
                <div className="rescue-management">
                  <div className="rescue-action-row">
                    <button
                      type="button"
                      className="btn secondary"
                      disabled={submitting}
                      onClick={() => onOpenEdit(resource)}
                    >
                      <Pencil size={14} aria-hidden="true" /> Edit
                    </button>
                    <button
                      type="button"
                      className="btn rescue-danger"
                      disabled={submitting}
                      onClick={() => onDelete(resource)}
                    >
                      <Trash2 size={14} aria-hidden="true" /> Delete
                    </button>
                  </div>
                </div>
              </div>
            </article>
          );
        })}
      </div>
    </section>
  );
}
