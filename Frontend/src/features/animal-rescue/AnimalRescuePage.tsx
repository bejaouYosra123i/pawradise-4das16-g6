import { useState, type FormEvent, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuth } from '../../auth/AuthProvider';
import {
  animalRescueApi,
  type MissionOutcome,
  type MissionStatus,
  type RequestStatus,
  type ResourceRequirement,
  type RescueMission,
  type RescueRequest,
  type RescueTeam,
  type TeamType,
  type UrgencyLevel,
} from '../../api/animal-rescue';
import './animal-rescue.css';

type Tab = 'requests' | 'missions' | 'teams' | 'resources' | 'report';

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

function label(value: string) {
  return value.toLowerCase().replaceAll('_', ' ').replace(/\b\w/g, (letter) => letter.toUpperCase());
}

function date(value: string | null) {
  if (!value) return '—';
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString('en-GB');
}

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : 'The request could not be completed.';
}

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

function Status({ value }: { value: string }) {
  const tone =
    value === 'CRITICAL' || value === 'HIGH' || value === 'REJECTED' || value === 'DISCARDED'
      ? 'status-danger'
      : value === 'PENDING' || value === 'PROPOSED' || value === 'REQUESTED'
        ? 'status-warn'
        : value === 'COMPLETED' || value === 'ALLOCATED' || value === 'AVAILABLE'
          ? 'status-ok'
          : 'status-neutral';
  return <span className={`status-badge ${tone}`}>{label(value)}</span>;
}

function QueryState({ loading, error }: { loading: boolean; error: unknown }) {
  if (loading) return <p className="rescue-note" role="status">Loading rescue data…</p>;
  if (error) return <p className="rescue-error" role="alert">{errorMessage(error)}</p>;
  return null;
}

function Field({
  label: fieldLabel,
  children,
}: {
  label: string;
  children: ReactNode;
}) {
  return <label className="form-field">{fieldLabel}{children}</label>;
}

function RequestForm({
  initial,
  onSubmit,
  submitting,
  submitLabel,
}: {
  initial?: RescueRequest;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  submitting: boolean;
  submitLabel: string;
}) {
  return (
    <form className="rescue-form" onSubmit={onSubmit}>
      <div className="rescue-form-grid">
        <Field label="Animal type">
          <input name="animalType" required maxLength={100} defaultValue={initial?.animalType ?? ''} />
        </Field>
        <Field label="Animal ID (optional)">
          <input name="animalId" type="number" min="1" defaultValue={initial?.animalId ?? ''} />
        </Field>
        <Field label="Your name">
          <input name="reporterName" required maxLength={150} defaultValue={initial?.reporterName ?? ''} />
        </Field>
        <Field label="Phone (optional)">
          <input name="reporterPhone" type="tel" defaultValue={initial?.reporterPhone ?? ''} />
        </Field>
        <Field label="Urgency">
          <select name="urgencyLevel" required defaultValue={initial?.urgencyLevel ?? 'MEDIUM'}>
            {urgencyLevels.map((level) => <option key={level} value={level}>{label(level)}</option>)}
          </select>
        </Field>
        <Field label="Location">
          <input name="locationAddress" required maxLength={250} defaultValue={initial?.locationAddress ?? ''} />
        </Field>
        <Field label="Photo URL (optional)">
          <input name="photoUrl" type="url" defaultValue={initial?.photoUrl ?? ''} />
        </Field>
      </div>
      <Field label="What happened?">
        <textarea name="description" required maxLength={1000} rows={4} defaultValue={initial?.description ?? ''} />
      </Field>
      <button className="btn primary" type="submit" disabled={submitting}>{submitLabel}</button>
    </form>
  );
}

function TeamForm({
  initial,
  onSubmit,
  submitting,
}: {
  initial?: RescueTeam;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  submitting: boolean;
}) {
  return (
    <form className="rescue-form" onSubmit={onSubmit}>
      <div className="rescue-form-grid">
        <Field label="Team name"><input name="name" required maxLength={120} defaultValue={initial?.name ?? ''} /></Field>
        <Field label="Team type">
          <select name="type" defaultValue={initial?.type ?? 'VOLUNTEER'}>
            {teamTypes.map((type) => <option key={type} value={type}>{label(type)}</option>)}
          </select>
        </Field>
        <Field label="Base zone"><input name="baseZone" required defaultValue={initial?.baseZone ?? ''} /></Field>
        <Field label="Rating (0–5)">
          <input name="rating" type="number" min="0" max="5" step="0.1" defaultValue={initial?.rating ?? ''} />
        </Field>
      </div>
      <Field label="Description"><textarea name="description" rows={2} defaultValue={initial?.description ?? ''} /></Field>
      <button className="btn primary" type="submit" disabled={submitting}>{initial ? 'Save team' : 'Add team'}</button>
    </form>
  );
}

function ResourceForm({
  initial,
  missions,
  onSubmit,
  submitting,
}: {
  initial?: ResourceRequirement;
  missions: RescueMission[];
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  submitting: boolean;
}) {
  return (
    <form className="rescue-form" onSubmit={onSubmit}>
      <div className="rescue-form-grid">
        <Field label="Mission">
          <select name="missionId" required defaultValue={initial?.missionId ?? ''}>
            <option value="" disabled>Select a mission</option>
            {missions.map((mission) => <option key={mission.id} value={mission.id}>{mission.missionCode}</option>)}
          </select>
        </Field>
        <Field label="Resource"><input name="itemName" required defaultValue={initial?.itemName ?? ''} /></Field>
        <Field label="Quantity">
          <input name="quantity" type="number" min="1" required defaultValue={initial?.quantity ?? 1} />
        </Field>
      </div>
      <button className="btn primary" type="submit" disabled={submitting}>{initial ? 'Save resource' : 'Add resource'}</button>
    </form>
  );
}

export default function AnimalRescuePage() {
  const auth = useAuth();
  const canManage = auth.hasRole('RESCUE_SERVICE', 'ADMIN');
  const canReport = auth.hasRole('USER', 'RESCUE_SERVICE', 'ADMIN');
  const [tab, setTab] = useState<Tab>(canManage ? 'requests' : 'missions');
  const [requestStatus, setRequestStatus] = useState<RequestStatus | ''>('');
  const [missionStatus, setMissionStatus] = useState<MissionStatus | ''>('');
  const [actionError, setActionError] = useState('');
  const [feedback, setFeedback] = useState('');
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
  const action = useMutation({
    mutationFn: (operation: () => Promise<unknown>) => operation(),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['animal-rescue'] });
    },
    onError: (error: Error) => setActionError(errorMessage(error)),
  });

  const perform = async (operation: () => Promise<unknown>, success: string) => {
    setActionError('');
    setFeedback('');
    try {
      await action.mutateAsync(operation);
      setFeedback(success);
      return true;
    } catch {
      return false;
    }
  };

  const tabs: { id: Tab; title: string; count?: number }[] = canManage
    ? [
        { id: 'requests', title: 'Requests', count: requests.data?.length },
        { id: 'missions', title: 'Missions', count: missions.data?.length },
        { id: 'teams', title: 'Teams', count: teams.data?.length },
        { id: 'resources', title: 'Resources', count: resources.data?.length },
      ]
    : [
        { id: 'missions', title: 'Missions', count: missions.data?.length },
        { id: 'report', title: 'Report an animal' },
      ];

  return (
    <section className="module animal-rescue">
      <header className="module-head rescue-heading">
        <div>
          <span className="eyebrow">PAWRADISE · ANIMAL RESCUE</span>
          <h1>Help an animal in need</h1>
          <p>Report an emergency and follow rescue teams from dispatch to outcome.</p>
        </div>
        <span className="rescue-role">{canManage ? 'Rescue team workspace' : canReport ? 'Community reporter' : 'Public view'}</span>
      </header>

      {!auth.ready && <p className="rescue-note" role="status">Checking your sign-in…</p>}
      {actionError && <p className="rescue-error" role="alert">{actionError}</p>}
      {feedback && <p className="rescue-success" role="status">{feedback}</p>}

      <nav className="tabs rescue-tabs" aria-label="Animal Rescue sections">
        {tabs.map((item) => (
          <button
            type="button"
            key={item.id}
            className={tab === item.id ? 'tab-active' : ''}
            aria-current={tab === item.id ? 'page' : undefined}
            onClick={() => setTab(item.id)}
          >
            {item.title}
            {item.count !== undefined && <span className="tab-count">{item.count}</span>}
          </button>
        ))}
      </nav>

      {tab === 'requests' && canManage && (
        <section aria-labelledby="requests-title">
          <div className="rescue-section-heading">
            <div><h2 id="requests-title">Rescue requests</h2><p>Review incoming reports and turn eligible requests into missions.</p></div>
            <label className="rescue-filter">Filter by status
              <select value={requestStatus} onChange={(event) => setRequestStatus(event.target.value as RequestStatus | '')}>
                <option value="">All statuses</option>
                {requestStatuses.map((status) => <option key={status} value={status}>{label(status)}</option>)}
              </select>
            </label>
          </div>
          <QueryState loading={requests.isLoading} error={requests.error} />
          {requests.data?.length === 0 && <p className="panel rescue-empty">No rescue requests match this filter.</p>}
          <div className="rescue-card-grid">
            {requests.data?.map((item: RescueRequest) => (
              <RequestCard
                key={item.id}
                item={item}
                canManage
                submitting={action.isPending}
                onUpdate={(input) => perform(() => animalRescueApi.updateRequest(item.id, input), 'Request updated.')}
                onDelete={() => perform(() => animalRescueApi.deleteRequest(item.id), 'Request deleted.')}
              />
            ))}
          </div>
          <CreateMissionForm
            requests={requests.data ?? []}
            submitting={action.isPending}
            onSubmit={(input) => perform(() => animalRescueApi.createMission(input), 'Mission created.')}
          />
        </section>
      )}

      {tab === 'missions' && (
        <section aria-labelledby="missions-title">
          <div className="rescue-section-heading">
            <div><h2 id="missions-title">Rescue missions</h2><p>Mission status and outcomes are visible to everyone.</p></div>
            <label className="rescue-filter">Filter by status
              <select value={missionStatus} onChange={(event) => setMissionStatus(event.target.value as MissionStatus | '')}>
                <option value="">All statuses</option>
                {missionStatuses.map((status) => <option key={status} value={status}>{label(status)}</option>)}
              </select>
            </label>
          </div>
          <QueryState loading={missions.isLoading} error={missions.error} />
          {missions.data?.length === 0 && <p className="panel rescue-empty">No missions match this filter.</p>}
          <div className="rescue-card-grid">
            {missions.data?.map((mission: RescueMission) => (
              <MissionCard
                key={mission.id}
                mission={mission}
                teams={teams.data ?? []}
                canManage={canManage}
                submitting={action.isPending}
                onUpdate={(input) => perform(() => animalRescueApi.updateMission(mission.id, input), 'Mission updated.')}
                onDelete={() => perform(() => animalRescueApi.deleteMission(mission.id), 'Mission deleted.')}
                onAction={perform}
              />
            ))}
          </div>
          {!canManage && !auth.authenticated && (
            <div className="panel rescue-callout">
              <h3>Need to report an animal?</h3>
              <p>Sign in with a Keycloak account that has the <code>USER</code> role to send a rescue request.</p>
              <button type="button" className="btn primary" onClick={auth.login}>Sign in to report</button>
            </div>
          )}
        </section>
      )}

      {tab === 'report' && (
        <section className="panel rescue-report-panel" aria-labelledby="report-title">
          <h2 id="report-title">Report an animal that needs help</h2>
          <p>Share the animal type, exact location and urgency so the rescue team can respond.</p>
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
                ).then((saved) => { if (saved) form.reset(); });
              }}
            />
          ) : (
            <div className="rescue-callout">
              <p>You need a Keycloak account with the <code>USER</code> role to send a rescue request.</p>
              <button type="button" className="btn primary" onClick={auth.login}>Sign in</button>
            </div>
          )}
        </section>
      )}

      {tab === 'teams' && canManage && (
        <TeamSection
          teams={teams.data ?? []}
          loading={teams.isLoading}
          error={teams.error}
          submitting={action.isPending}
          onCreate={(input) => perform(() => animalRescueApi.createTeam(input), 'Team added.')}
          onUpdate={(team, input) => perform(() => animalRescueApi.updateTeam(team.id, input), 'Team updated.')}
          onDelete={(team) => perform(() => animalRescueApi.deleteTeam(team.id), 'Team deleted.')}
        />
      )}

      {tab === 'resources' && canManage && (
        <ResourceSection
          resources={resources.data ?? []}
          missions={missions.data ?? []}
          loading={resources.isLoading}
          error={resources.error}
          submitting={action.isPending}
          onCreate={(input) => perform(() => animalRescueApi.createResource(input), 'Resource requirement added.')}
          onUpdate={(resource, input) => perform(() => animalRescueApi.updateResource(resource.id, input), 'Resource requirement updated.')}
          onDelete={(resource) => perform(() => animalRescueApi.deleteResource(resource.id), 'Resource requirement deleted.')}
        />
      )}
    </section>
  );
}

function RequestCard({
  item,
  canManage,
  submitting,
  onUpdate,
  onDelete,
}: {
  item: RescueRequest;
  canManage: boolean;
  submitting: boolean;
  onUpdate: (input: ReturnType<typeof requestInput>) => Promise<boolean>;
  onDelete: () => Promise<boolean>;
}) {
  return (
    <article className="rescue-card">
      <div className="rescue-card-top"><span className="rescue-id">Request #{item.id}</span><Status value={item.status} /></div>
      <div className="rescue-title-row"><h3>{item.animalType}</h3><Status value={item.urgencyLevel} /></div>
      <p className="rescue-location">{item.locationAddress}</p>
      <p>{item.description}</p>
      <dl className="rescue-facts">
        <div><dt>Reported by</dt><dd>{item.reporterName}</dd></div>
        <div><dt>Phone</dt><dd>{item.reporterPhone || 'Not provided'}</dd></div>
        <div><dt>Reported</dt><dd>{date(item.reportedAt)}</dd></div>
        {item.urgencyScore !== null && <div><dt>Urgency score</dt><dd>{item.urgencyScore}</dd></div>}
      </dl>
      {item.photoUrl && <a className="rescue-link" href={item.photoUrl} target="_blank" rel="noreferrer">Open animal photo</a>}
      {canManage && (
        <details className="rescue-edit">
          <summary>Manage request</summary>
          <RequestForm
            initial={item}
            submitting={submitting}
            submitLabel="Save changes"
            onSubmit={(event) => {
              event.preventDefault();
              const form = event.currentTarget;
              void onUpdate(requestInput(new FormData(form)));
            }}
          />
          <button type="button" className="btn rescue-danger" disabled={submitting} onClick={() => {
            if (window.confirm(`Delete request #${item.id}?`)) void onDelete();
          }}>Delete request</button>
        </details>
      )}
    </article>
  );
}

function CreateMissionForm({
  requests,
  submitting,
  onSubmit,
}: {
  requests: RescueRequest[];
  submitting: boolean;
  onSubmit: (input: { requestId: number; missionCode: string; animalCondition: string | null }) => Promise<boolean>;
}) {
  const eligible = requests.filter((request) => request.status === 'PENDING');
  return (
    <details className="panel rescue-create-mission">
      <summary>Create a mission from a pending request</summary>
      {eligible.length === 0 ? <p className="rescue-note">There are no pending requests available to convert.</p> : (
        <form className="rescue-form" onSubmit={(event) => {
          event.preventDefault();
          const form = event.currentTarget;
          const data = new FormData(form);
          void onSubmit({
            requestId: Number(data.get('requestId')),
            missionCode: text(data, 'missionCode'),
            animalCondition: nullableText(data, 'animalCondition'),
          }).then((saved) => { if (saved) form.reset(); });
        }}>
          <div className="rescue-form-grid">
            <Field label="Pending request">
              <select name="requestId" required defaultValue="">
                <option value="" disabled>Select a request</option>
                {eligible.map((request) => <option value={request.id} key={request.id}>#{request.id} · {request.animalType} · {request.locationAddress}</option>)}
              </select>
            </Field>
            <Field label="Mission code"><input name="missionCode" required maxLength={80} placeholder="RES-2026-001" /></Field>
          </div>
          <Field label="Animal condition (optional)"><input name="animalCondition" /></Field>
          <button className="btn primary" type="submit" disabled={submitting}>Create mission</button>
        </form>
      )}
    </details>
  );
}

function MissionCard({
  mission,
  teams,
  canManage,
  submitting,
  onUpdate,
  onDelete,
  onAction,
}: {
  mission: RescueMission;
  teams: RescueTeam[];
  canManage: boolean;
  submitting: boolean;
  onUpdate: (input: { requestId: number; missionCode: string; animalCondition: string | null }) => Promise<boolean>;
  onDelete: () => Promise<boolean>;
  onAction: (operation: () => Promise<unknown>, success: string) => Promise<boolean>;
}) {
  const availableTeams = teams.filter((team) => team.available);
  const canAssign = mission.status === 'PROPOSED';
  const canStart = mission.status === 'ASSIGNED';
  const canRequestResources = mission.teamId !== null && mission.status !== 'COMPLETED';
  const canComplete =
    mission.teamId !== null && (mission.status === 'ASSIGNED' || mission.status === 'ON_SITE');

  return (
    <article className="rescue-card">
      <div className="rescue-card-top"><span className="rescue-id">Mission #{mission.id}</span><Status value={mission.status} /></div>
      <h3>{mission.missionCode}</h3>
      <dl className="rescue-facts">
        <div><dt>Request</dt><dd>#{mission.requestId}</dd></div>
        <div><dt>Assigned team</dt><dd>{mission.teamId ? `#${mission.teamId}` : 'Not assigned'}</dd></div>
        <div><dt>Created</dt><dd>{date(mission.createdAt)}</dd></div>
        {mission.startedAt && <div><dt>Started</dt><dd>{date(mission.startedAt)}</dd></div>}
        {mission.completedAt && <div><dt>Completed</dt><dd>{date(mission.completedAt)}</dd></div>}
        {mission.outcome && <div><dt>Outcome</dt><dd>{label(mission.outcome)}</dd></div>}
        {mission.animalCondition && <div><dt>Animal condition</dt><dd>{mission.animalCondition}</dd></div>}
      </dl>
      {mission.readyForAdoption !== null && <p className="rescue-note">Ready for adoption: {mission.readyForAdoption ? 'Yes' : 'No'}</p>}
      {canManage && (
        <div className="rescue-management">
          <div className="rescue-action-row">
            <button type="button" className="btn secondary" onClick={() => {
              void onAction(() => animalRescueApi.smartAssign(mission.id), 'The best available team was assigned.');
            }} disabled={submitting || !canAssign}>Smart assign</button>
            <form className="rescue-inline-form" onSubmit={(event) => {
              event.preventDefault();
              const teamId = Number(new FormData(event.currentTarget).get('teamId'));
              void onAction(() => animalRescueApi.assignTeam(mission.id, teamId), 'Team assigned.');
            }}>
              <select aria-label={`Team for ${mission.missionCode}`} name="teamId" required defaultValue="">
                <option value="" disabled>Choose available team</option>
                {availableTeams.map((team) => <option key={team.id} value={team.id}>{team.name} · {label(team.type)}</option>)}
              </select>
              <button type="submit" className="btn secondary" disabled={submitting || !canAssign || availableTeams.length === 0}>Assign</button>
            </form>
            <button type="button" className="btn secondary" onClick={() => {
              void onAction(() => animalRescueApi.startMission(mission.id), 'Mission started.');
            }} disabled={submitting || !canStart}>Start mission</button>
            <button type="button" className="btn secondary" onClick={() => {
              void onAction(
                () => animalRescueApi.dispatch(mission.id, { items: [], note: null }),
                'Dispatch completed: team selection and resource request were sent.',
              );
            }} disabled={submitting || !canAssign}>Dispatch with safety kit</button>
          </div>
          {!canAssign && !canStart && !canComplete && <p className="rescue-note">This mission is {label(mission.status).toLowerCase()}; assignment and lifecycle actions are unavailable in this state.</p>}
          <details className="rescue-edit">
            <summary>More mission actions</summary>
            {canRequestResources ? <>
              <form className="rescue-form" onSubmit={(event) => {
                event.preventDefault();
                const data = new FormData(event.currentTarget);
                const itemName = text(data, 'itemName');
                const quantity = Number(data.get('quantity'));
                void onAction(
                  () => animalRescueApi.requestResources(mission.id, {
                    items: [{ itemName, quantity }],
                    note: nullableText(data, 'resourceNote'),
                  }),
                  'Resource request sent.',
                );
              }}>
                <h4>Request resources from Donation</h4>
                <div className="rescue-form-grid">
                  <Field label="Resource"><input name="itemName" required /></Field>
                  <Field label="Quantity"><input name="quantity" type="number" min="1" required defaultValue="1" /></Field>
                </div>
                <Field label="Note (optional)"><input name="resourceNote" /></Field>
                <button className="btn secondary" type="submit" disabled={submitting}>Request resource</button>
              </form>
              <form className="rescue-form" onSubmit={(event) => {
                event.preventDefault();
                const data = new FormData(event.currentTarget);
                const itemName = text(data, 'procureItem');
                void onAction(
                  () => animalRescueApi.procureResources(mission.id, {
                    items: [{ itemName, quantity: Number(data.get('procureQuantity')) }],
                    paymentMethod: nullableText(data, 'paymentMethod'),
                    note: nullableText(data, 'procureNote'),
                  }),
                  'Hybrid procurement request sent.',
                );
              }}>
                <h4>Procure resources from Marketplace and Donation</h4>
                <div className="rescue-form-grid">
                  <Field label="Resource"><input name="procureItem" required /></Field>
                  <Field label="Quantity"><input name="procureQuantity" type="number" min="1" required defaultValue="1" /></Field>
                  <Field label="Payment method">
                    <select name="paymentMethod" defaultValue="CASH_ON_DELIVERY">
                      <option value="CASH_ON_DELIVERY">Cash on delivery</option>
                      <option value="CARD_TEST">Test card</option>
                    </select>
                  </Field>
                </div>
                <Field label="Note (optional)"><input name="procureNote" /></Field>
                <button className="btn secondary" type="submit" disabled={submitting}>Procure resource</button>
              </form>
            </> : <p className="rescue-note">Assign a team before requesting mission resources.</p>}
            <button type="button" className="btn secondary" disabled={submitting} onClick={() => {
              void onAction(() => animalRescueApi.syncResources(mission.id), 'Resources synchronized with Donation.');
            }}>Sync resource status</button>
          </details>
          {canComplete && (
            <form className="rescue-form rescue-complete-form" onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void onAction(
                () => animalRescueApi.completeMission(mission.id, {
                  outcome: text(data, 'outcome') as MissionOutcome,
                  animalCondition: nullableText(data, 'completionCondition'),
                  readyForAdoption: data.get('readyForAdoption') === 'on',
                }),
                'Mission completed.',
              );
            }}>
              <h4>Complete mission</h4>
              <Field label="Outcome">
                <select name="outcome" required defaultValue="">
                  <option value="" disabled>Select outcome</option>
                  {missionOutcomes.map((outcome) => <option value={outcome} key={outcome}>{label(outcome)}</option>)}
                </select>
              </Field>
              <Field label="Animal condition"><textarea name="completionCondition" rows={2} /></Field>
              <label className="check-field"><input type="checkbox" name="readyForAdoption" /> Animal is ready for adoption</label>
              <button className="btn primary" type="submit" disabled={submitting}>Save outcome</button>
            </form>
          )}
          <details className="rescue-edit">
            <summary>Edit or delete mission</summary>
            <form className="rescue-form" onSubmit={(event) => {
              event.preventDefault();
              const data = new FormData(event.currentTarget);
              void onUpdate({
                requestId: Number(data.get('requestId')),
                missionCode: text(data, 'missionCode'),
                animalCondition: nullableText(data, 'animalCondition'),
              });
            }}>
              <div className="rescue-form-grid">
                <Field label="Request ID"><input type="number" name="requestId" required defaultValue={mission.requestId} /></Field>
                <Field label="Mission code"><input name="missionCode" required defaultValue={mission.missionCode} /></Field>
              </div>
              <Field label="Animal condition"><input name="animalCondition" defaultValue={mission.animalCondition ?? ''} /></Field>
              <button className="btn secondary" type="submit" disabled={submitting}>Save mission</button>
            </form>
            <button type="button" className="btn rescue-danger" disabled={submitting} onClick={() => {
              if (window.confirm(`Delete mission ${mission.missionCode}?`)) void onDelete();
            }}>Delete mission</button>
          </details>
        </div>
      )}
      {!canManage && <p className="rescue-note">For animal safety, mission dispatch details are available to rescue staff.</p>}
    </article>
  );
}

function TeamSection({
  teams,
  loading,
  error,
  submitting,
  onCreate,
  onUpdate,
  onDelete,
}: {
  teams: RescueTeam[];
  loading: boolean;
  error: unknown;
  submitting: boolean;
  onCreate: (input: { name: string; type: TeamType; description: string | null; baseZone: string; rating: number | null }) => Promise<boolean>;
  onUpdate: (team: RescueTeam, input: { name: string; type: TeamType; description: string | null; baseZone: string; rating: number | null }) => Promise<boolean>;
  onDelete: (team: RescueTeam) => Promise<boolean>;
}) {
  const submit = (event: FormEvent<HTMLFormElement>, team?: RescueTeam) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const input = {
      name: text(data, 'name'),
      type: text(data, 'type') as TeamType,
      description: nullableText(data, 'description'),
      baseZone: text(data, 'baseZone'),
      rating: nullableNumber(data, 'rating'),
    };
    void (team ? onUpdate(team, input) : onCreate(input)).then((saved) => { if (saved) form.reset(); });
  };

  return (
    <section aria-labelledby="teams-title">
      <div className="rescue-section-heading"><div><h2 id="teams-title">Rescue teams</h2><p>Manage veterinary, association and volunteer teams.</p></div></div>
      <QueryState loading={loading} error={error} />
      <details className="panel rescue-create-mission">
        <summary>Add a team</summary>
        <TeamForm submitting={submitting} onSubmit={(event) => submit(event)} />
      </details>
      {teams.length === 0 && !loading && <p className="panel rescue-empty">No teams have been registered yet.</p>}
      <div className="rescue-card-grid">
        {teams.map((team) => (
          <article className="rescue-card" key={team.id}>
            <div className="rescue-card-top"><span className="rescue-id">Team #{team.id}</span><Status value={team.status} /></div>
            <div className="rescue-title-row"><h3>{team.name}</h3><Status value={team.type} /></div>
            <p className="rescue-location">{team.baseZone}</p>
            <p>{team.description || 'No description provided.'}</p>
            <p className="rescue-note">Rating: {team.rating ?? 'Not rated'} · {team.available ? 'Available for assignment' : 'Not available'}</p>
            <details className="rescue-edit">
              <summary>Edit team</summary>
              <TeamForm initial={team} submitting={submitting} onSubmit={(event) => submit(event, team)} />
              <button type="button" className="btn rescue-danger" disabled={submitting} onClick={() => {
                if (window.confirm(`Delete team ${team.name}?`)) void onDelete(team);
              }}>Delete team</button>
            </details>
          </article>
        ))}
      </div>
    </section>
  );
}

function ResourceSection({
  resources,
  missions,
  loading,
  error,
  submitting,
  onCreate,
  onUpdate,
  onDelete,
}: {
  resources: ResourceRequirement[];
  missions: RescueMission[];
  loading: boolean;
  error: unknown;
  submitting: boolean;
  onCreate: (input: { missionId: number; itemName: string; quantity: number }) => Promise<boolean>;
  onUpdate: (resource: ResourceRequirement, input: { missionId: number; itemName: string; quantity: number }) => Promise<boolean>;
  onDelete: (resource: ResourceRequirement) => Promise<boolean>;
}) {
  const submit = (event: FormEvent<HTMLFormElement>, resource?: ResourceRequirement) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const input = {
      missionId: Number(data.get('missionId')),
      itemName: text(data, 'itemName'),
      quantity: Number(data.get('quantity')),
    };
    void (resource ? onUpdate(resource, input) : onCreate(input)).then((saved) => { if (saved) form.reset(); });
  };

  return (
    <section aria-labelledby="resources-title">
      <div className="rescue-section-heading"><div><h2 id="resources-title">Resource requirements</h2><p>Track supplies requested for each rescue mission.</p></div></div>
      <QueryState loading={loading} error={error} />
      <details className="panel rescue-create-mission">
        <summary>Add a resource requirement</summary>
        {missions.length > 0
          ? <ResourceForm missions={missions} submitting={submitting} onSubmit={(event) => submit(event)} />
          : <p className="rescue-note">Create a mission before adding its resource requirements.</p>}
      </details>
      {resources.length === 0 && !loading && <p className="panel rescue-empty">No resource requirements have been recorded.</p>}
      <div className="rescue-card-grid">
        {resources.map((resource) => (
          <article className="rescue-card" key={resource.id}>
            <div className="rescue-card-top"><span className="rescue-id">Resource #{resource.id}</span><Status value={resource.status} /></div>
            <h3>{resource.itemName}</h3>
            <p className="rescue-note">Quantity: {resource.quantity} · Mission #{resource.missionId}</p>
            {resource.externalRequestId && <p className="rescue-note">Donation request: {resource.externalRequestId}</p>}
            <details className="rescue-edit">
              <summary>Edit resource</summary>
              <ResourceForm
                initial={resource}
                missions={missions}
                submitting={submitting}
                onSubmit={(event) => submit(event, resource)}
              />
              <button type="button" className="btn rescue-danger" disabled={submitting} onClick={() => {
                if (window.confirm(`Delete ${resource.itemName} requirement?`)) void onDelete(resource);
              }}>Delete resource</button>
            </details>
          </article>
        ))}
      </div>
    </section>
  );
}
