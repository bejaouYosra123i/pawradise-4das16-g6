import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Coins, FileText, HeartHandshake, Package, Plus, RefreshCw } from 'lucide-react';
import {
  donationApi,
  type Campaign,
  type CampaignReport,
  type DonationReceipt,
  type Donor,
  type InventoryItem,
  type ResourceRequest,
  type Sponsorship,
} from '../../api/donation';
import { ApiError } from '../../api/http';
import { useAuth } from '../../auth/AuthProvider';
import { Field, Modal, Select, StatusBadge, Toast } from '../../components/ui';
import '../marketplace/marketplace.css';

type TabKey = 'campaigns' | 'sponsorships' | 'receipts' | 'resources';

function formatAmount(value: number | undefined, currency = 'TND') {
  const num = Number(value ?? 0);
  return `${new Intl.NumberFormat('en-GB', { maximumFractionDigits: 2 }).format(num)} ${currency}`;
}

function formatDate(value: string | undefined) {
  if (!value) return '-';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value.slice(0, 10);
  return new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium' }).format(d);
}

function errorMessage(err: unknown) {
  if (err instanceof ApiError) {
    if (err.status === 401) return 'Sign-in required to access Donations & Resources.';
    if (err.status === 403) return err.message || 'Access denied for your role.';
    return err.message;
  }
  return 'Unexpected error while loading Donations & Resources.';
}

export default function DonationPage() {
  const auth = useAuth();
  const [tab, setTab] = useState<TabKey>('campaigns');
  const [reportId, setReportId] = useState<string | null>(null);
  const [creatingSponsorship, setCreatingSponsorship] = useState(false);
  const [toast, setToast] = useState<{ message: string; kind: 'success' | 'error' } | null>(null);

  if (!auth.authenticated) {
    return (
      <section className="mp-shell">
        <div className="panel error" role="alert">
          <h1>Donations &amp; Resources</h1>
          <p>Sign in with Keycloak to browse fundraising campaigns, sponsorships, receipts, and shared resource stock.</p>
          <button type="button" className="btn primary" onClick={auth.login}>
            Sign in
          </button>
        </div>
      </section>
    );
  }

  return (
    <section className="mp-shell">
      <div className="mp-topbar">
        <nav className="mp-subnav" aria-label="Donations navigation">
          <button type="button" className={`btn mp-btn-sm ${tab === 'campaigns' ? 'primary' : 'secondary'}`} onClick={() => setTab('campaigns')}>
            <Coins size={15} style={{ marginRight: 6 }} />
            Campaigns
          </button>
          <button type="button" className={`btn mp-btn-sm ${tab === 'sponsorships' ? 'primary' : 'secondary'}`} onClick={() => setTab('sponsorships')}>
            <HeartHandshake size={15} style={{ marginRight: 6 }} />
            Sponsorships
          </button>
          <button type="button" className={`btn mp-btn-sm ${tab === 'receipts' ? 'primary' : 'secondary'}`} onClick={() => setTab('receipts')}>
            <FileText size={15} style={{ marginRight: 6 }} />
            Receipts
          </button>
          <button type="button" className={`btn mp-btn-sm ${tab === 'resources' ? 'primary' : 'secondary'}`} onClick={() => setTab('resources')}>
            <Package size={15} style={{ marginRight: 6 }} />
            Resources &amp; Stock
          </button>
        </nav>
      </div>

      <header className="module-head">
        <div>
          <span className="eyebrow">PAWRADISE · Shared Microservice (Node.js + MongoDB + RabbitMQ)</span>
          <h1 style={{ margin: '4px 0 0', fontSize: 'clamp(26px, 3vw, 38px)' }}>Donations &amp; Resources</h1>
          <p style={{ margin: '6px 0 0' }}>
            Coordinate fundraising campaigns, animal sponsorships, receipts, and shared shelter supplies across services.
          </p>
        </div>
        {tab === 'sponsorships' && (
          <button type="button" className="btn primary mp-btn-sm" onClick={() => setCreatingSponsorship(true)}>
            <Plus size={16} style={{ marginRight: 6 }} />
            New sponsorship
          </button>
        )}
      </header>

      {tab === 'campaigns' && <CampaignsTab onOpenReport={(id) => setReportId(id)} />}
      {tab === 'sponsorships' && (
        <SponsorshipsTab
          onNotify={(message, kind = 'success') => setToast({ message, kind })}
        />
      )}
      {tab === 'receipts' && <ReceiptsTab />}
      {tab === 'resources' && <ResourcesTab />}

      {reportId && <CampaignReportModal campaignId={reportId} onClose={() => setReportId(null)} />}
      {creatingSponsorship && (
        <CreateSponsorshipModal
          onClose={() => setCreatingSponsorship(false)}
          onCreated={() => {
            setCreatingSponsorship(false);
            setToast({ message: 'Sponsorship created.', kind: 'success' });
          }}
          onError={(message) => setToast({ message, kind: 'error' })}
        />
      )}
      {toast && <Toast message={toast.message} kind={toast.kind} onClose={() => setToast(null)} />}
    </section>
  );
}

function CampaignsTab({ onOpenReport }: { onOpenReport: (id: string) => void }) {
  const campaigns = useQuery({ queryKey: ['don-campaigns'], queryFn: donationApi.campaigns });

  if (campaigns.isLoading) return <div className="panel loading">Loading campaigns...</div>;
  if (campaigns.isError) {
    return (
      <div className="panel error" role="alert">
        <h2>Unable to load campaigns</h2>
        <p>{errorMessage(campaigns.error)}</p>
        <button type="button" className="btn secondary" onClick={() => void campaigns.refetch()}>
          <RefreshCw size={14} style={{ marginRight: 6 }} />
          Retry
        </button>
      </div>
    );
  }

  const items: Campaign[] = campaigns.data?.items ?? [];
  if (items.length === 0) {
    return (
      <div className="panel empty mp-empty">
        <h2>No fundraising campaigns yet</h2>
        <p className="muted">Create a campaign through Swagger UI or Postman to track donations and reports.</p>
      </div>
    );
  }

  return (
    <div style={{ display: 'grid', gap: 16 }}>
      {items.map((c) => {
        const pct = c.goalAmount > 0 ? Math.min(100, Math.round((c.currentAmount / c.goalAmount) * 100)) : 0;
        const remaining = c.currentAmount - (c.spentAmount || 0);
        return (
          <article key={c._id} className="panel" style={{ margin: 0 }}>
            <div className="card-heading" style={{ flexWrap: 'wrap' }}>
              <div>
                <h2 style={{ margin: '0 0 4px' }}>{c.title}</h2>
                <span className="muted" style={{ fontSize: 13 }}>
                  Shelter: {c.shelterId} · Ends {formatDate(c.endDate)}
                </span>
              </div>
              <StatusBadge status={c.status} />
            </div>
            {c.description && <p style={{ margin: '10px 0' }}>{c.description}</p>}
            <div className="mp-dist-row" style={{ margin: '14px 0' }}>
              <div className="mp-dist-labels">
                <span>Raised: <strong>{formatAmount(c.currentAmount, c.currency)}</strong> / {formatAmount(c.goalAmount, c.currency)}</span>
                <strong>{pct}%</strong>
              </div>
              <div className="mp-dist-track">
                <span style={{ width: `${Math.max(2, pct)}%`, background: 'var(--orange)' }} />
              </div>
            </div>
            <div className="card-heading" style={{ flexWrap: 'wrap' }}>
              <span className="muted" style={{ fontSize: 13 }}>
                Spent: {formatAmount(c.spentAmount, c.currency)} · Remaining budget: <strong>{formatAmount(remaining, c.currency)}</strong>
              </span>
              <button type="button" className="btn secondary mp-btn-sm" onClick={() => onOpenReport(c._id)}>
                View consolidated report
              </button>
            </div>
          </article>
        );
      })}
    </div>
  );
}

function CampaignReportModal({ campaignId, onClose }: { campaignId: string; onClose: () => void }) {
  const report = useQuery({
    queryKey: ['don-campaign-report', campaignId],
    queryFn: () => donationApi.campaignReport(campaignId),
  });

  const data: CampaignReport | undefined = report.data;

  return (
    <Modal title="Consolidated Campaign Report" onClose={onClose} wide>
      {report.isLoading && <p className="muted">Aggregating campaign, Marketplace orders, and Rescue missions...</p>}
      {report.isError && <div className="mp-alert danger">{errorMessage(report.error)}</div>}
      {data && (
        <div style={{ display: 'grid', gap: 16 }}>
          <div className="mp-kpis" style={{ gridTemplateColumns: 'repeat(2, minmax(0, 1fr))' }}>
            <div className="mp-kpi">
              <span>Raised / Goal</span>
              <strong>{formatAmount(data.campaign.currentAmount)}</strong>
              <small>{data.campaign.progressPercent}% of {formatAmount(data.campaign.goalAmount)}</small>
            </div>
            <div className="mp-kpi">
              <span>Remaining budget</span>
              <strong>{formatAmount(data.campaign.remainingBudget)}</strong>
              <small>Spent: {formatAmount(data.campaign.spentAmount)}</small>
            </div>
            <div className="mp-kpi">
              <span>Marketplace orders</span>
              <strong>{data.marketplaceOrders.available ? data.marketplaceOrders.count : 'Unavailable'}</strong>
              <small>{data.marketplaceOrders.available ? formatAmount(data.marketplaceOrders.totalOrdered) : 'Requires DONATION_SERVICE role'}</small>
            </div>
            <div className="mp-kpi">
              <span>Rescue missions</span>
              <strong>{data.rescueMissions.available ? data.rescueMissions.count : 'Unavailable'}</strong>
              <small>{data.rescueMissions.available ? `${data.rescueMissions.completedCount} completed, ${data.rescueMissions.activeCount} active` : 'Service unavailable'}</small>
            </div>
          </div>
          <p className="muted" style={{ margin: 0, fontSize: 13 }}>
            Donations recorded: {data.campaign.donationsCount ?? 0} · Receipts issued: {data.campaign.receiptsCount ?? 0}
          </p>
        </div>
      )}
    </Modal>
  );
}

function SponsorshipsTab({ onNotify }: { onNotify: (msg: string, kind?: 'success' | 'error') => void }) {
  const qc = useQueryClient();
  const list = useQuery({ queryKey: ['don-sponsorships'], queryFn: donationApi.sponsorships });
  const summary = useQuery({ queryKey: ['don-sponsorship-summary'], queryFn: donationApi.sponsorshipSummary });

  const action = useMutation({
    mutationFn: ({ id, op }: { id: string; op: 'pause' | 'resume' | 'end' }) =>
      op === 'pause' ? donationApi.pauseSponsorship(id) : op === 'resume' ? donationApi.resumeSponsorship(id) : donationApi.endSponsorship(id),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['don-sponsorships'] });
      void qc.invalidateQueries({ queryKey: ['don-sponsorship-summary'] });
      onNotify('Sponsorship status updated.');
    },
    onError: (err: unknown) => onNotify(errorMessage(err), 'error'),
  });

  if (list.isLoading) return <div className="panel loading">Loading sponsorships...</div>;
  if (list.isError) {
    return (
      <div className="panel error" role="alert">
        <h2>Unable to load sponsorships</h2>
        <p>{errorMessage(list.error)}</p>
      </div>
    );
  }

  const items: Sponsorship[] = list.data?.items ?? [];

  return (
    <div style={{ display: 'grid', gap: 16 }}>
      {summary.data && (
        <div className="mp-kpis">
          <div className="mp-kpi"><span>Total</span><strong>{summary.data.total}</strong></div>
          <div className="mp-kpi"><span>Active</span><strong>{summary.data.byStatus.ACTIVE}</strong></div>
          <div className="mp-kpi"><span>Paused</span><strong>{summary.data.byStatus.PAUSED}</strong></div>
          <div className="mp-kpi"><span>Active amount</span><strong>{formatAmount(summary.data.activeMonthlyAmount)}</strong></div>
        </div>
      )}

      {items.length === 0 ? (
        <div className="panel empty mp-empty">
          <h2>No sponsorships yet</h2>
          <p className="muted">Create a sponsorship for an available animal or shelter organization.</p>
        </div>
      ) : (
        <div className="mp-table-wrap">
          <table className="mp-table">
            <thead>
              <tr>
                <th>Donor</th>
                <th>Target</th>
                <th>Amount</th>
                <th>Frequency</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {items.map((sp) => {
                const donorLabel = typeof sp.donorId === 'object' && sp.donorId
                  ? `${sp.donorId.firstName} ${sp.donorId.lastName}`
                  : String(sp.donorId);
                return (
                  <tr key={sp._id}>
                    <td>{donorLabel}</td>
                    <td>{sp.targetType === 'ANIMAL' ? `Animal #${sp.animalId}` : `Shelter ${sp.shelterId}`}</td>
                    <td><strong>{formatAmount(sp.amount, sp.currency)}</strong></td>
                    <td>{sp.frequency}</td>
                    <td><StatusBadge status={sp.status} /></td>
                    <td>
                      <div className="mp-table-actions">
                        {sp.status === 'ACTIVE' && (
                          <button type="button" className="btn secondary mp-btn-sm" disabled={action.isPending} onClick={() => action.mutate({ id: sp._id, op: 'pause' })}>
                            Pause
                          </button>
                        )}
                        {sp.status === 'PAUSED' && (
                          <button type="button" className="btn primary mp-btn-sm" disabled={action.isPending} onClick={() => action.mutate({ id: sp._id, op: 'resume' })}>
                            Resume
                          </button>
                        )}
                        {sp.status !== 'ENDED' && (
                          <button type="button" className="btn secondary mp-btn-sm" disabled={action.isPending} onClick={() => action.mutate({ id: sp._id, op: 'end' })}>
                            End
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

function CreateSponsorshipModal({
  onClose,
  onCreated,
  onError,
}: {
  onClose: () => void;
  onCreated: () => void;
  onError: (msg: string) => void;
}) {
  const qc = useQueryClient();
  const donors = useQuery({ queryKey: ['don-donors'], queryFn: donationApi.donors });
  const [donorId, setDonorId] = useState('');
  const [targetType, setTargetType] = useState<'ANIMAL' | 'ORGANIZATION'>('ORGANIZATION');
  const [targetId, setTargetId] = useState('');
  const [amount, setAmount] = useState('50');
  const [frequency, setFrequency] = useState<'ONE_TIME' | 'MONTHLY' | 'YEARLY'>('MONTHLY');

  const create = useMutation({
    mutationFn: () =>
      donationApi.createSponsorship({
        donorId,
        targetType,
        animalId: targetType === 'ANIMAL' ? targetId.trim() : undefined,
        shelterId: targetType === 'ORGANIZATION' ? targetId.trim() : undefined,
        amount: Number(amount),
        frequency,
      }),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['don-sponsorships'] });
      void qc.invalidateQueries({ queryKey: ['don-sponsorship-summary'] });
      onCreated();
    },
    onError: (err: unknown) => onError(errorMessage(err)),
  });

  const donorList: Donor[] = donors.data?.items ?? [];

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!donorId || !targetId.trim() || Number(amount) < 1) {
      onError('Select a donor, provide a target ID, and enter an amount >= 1.');
      return;
    }
    create.mutate();
  };

  return (
    <Modal title="New sponsorship" onClose={onClose}>
      <form onSubmit={submit} style={{ display: 'grid', gap: 14 }}>
        <Select label="Donor" value={donorId} onChange={(e) => setDonorId(e.target.value)}>
          <option value="">Select donor...</option>
          {donorList.map((d) => (
            <option key={d._id} value={d._id}>
              {d.firstName} {d.lastName}{d.email ? ` (${d.email})` : ''}
            </option>
          ))}
        </Select>
        <Select label="Target type" value={targetType} onChange={(e) => setTargetType(e.target.value as 'ANIMAL' | 'ORGANIZATION')}>
          <option value="ORGANIZATION">Organization / Shelter</option>
          <option value="ANIMAL">Animal (verified via Adoption service)</option>
        </Select>
        <Field label={targetType === 'ANIMAL' ? 'Animal ID' : 'Shelter ID'} required>
          <input value={targetId} onChange={(e) => setTargetId(e.target.value)} placeholder={targetType === 'ANIMAL' ? 'e.g. 1' : 'e.g. REF-1'} />
        </Field>
        <Field label="Amount (TND)" required>
          <input type="number" min="1" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </Field>
        <Select label="Frequency" value={frequency} onChange={(e) => setFrequency(e.target.value as 'ONE_TIME' | 'MONTHLY' | 'YEARLY')}>
          <option value="MONTHLY">Monthly</option>
          <option value="YEARLY">Yearly</option>
          <option value="ONE_TIME">One-time</option>
        </Select>
        <div className="dialog-actions" style={{ padding: 0, justifyContent: 'flex-end' }}>
          <button type="button" className="btn secondary" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn primary" disabled={create.isPending}>
            {create.isPending ? 'Saving...' : 'Create'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function ReceiptsTab() {
  const receipts = useQuery({ queryKey: ['don-receipts'], queryFn: donationApi.receipts });

  if (receipts.isLoading) return <div className="panel loading">Loading receipts...</div>;
  if (receipts.isError) {
    return (
      <div className="panel error" role="alert">
        <h2>Unable to load receipts</h2>
        <p>{errorMessage(receipts.error)}</p>
      </div>
    );
  }

  const items: DonationReceipt[] = receipts.data?.items ?? [];
  if (items.length === 0) {
    return (
      <div className="panel empty mp-empty">
        <h2>No receipts issued yet</h2>
        <p className="muted">Receipts are generated automatically for delivered campaign orders via RabbitMQ or on demand.</p>
      </div>
    );
  }

  return (
    <div className="mp-table-wrap">
      <table className="mp-table">
        <thead>
          <tr>
            <th>Receipt Number</th>
            <th>Type</th>
            <th>Reference</th>
            <th>Amount</th>
            <th>Issued</th>
          </tr>
        </thead>
        <tbody>
          {items.map((r) => (
            <tr key={r._id}>
              <td><strong>{r.receiptNumber}</strong></td>
              <td><StatusBadge status={r.type === 'DONATION' ? 'COMPLETED' : 'IN_PROGRESS'} label={r.type} /></td>
              <td>{r.orderId ? `Order #${r.orderId}` : r.campaignId ? `Campaign ${r.campaignId.slice(-6)}` : '-'}</td>
              <td><strong>{formatAmount(r.amount, r.currency)}</strong></td>
              <td>{formatDate(r.issuedAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function ResourcesTab() {
  const inventory = useQuery({ queryKey: ['don-inventory'], queryFn: donationApi.inventory });
  const requests = useQuery({ queryKey: ['don-resource-requests'], queryFn: donationApi.resourceRequests });

  if (inventory.isLoading || requests.isLoading) return <div className="panel loading">Loading shared resources...</div>;
  if (inventory.isError || requests.isError) {
    return (
      <div className="panel error" role="alert">
        <h2>Unable to load shared resources</h2>
        <p>{errorMessage(inventory.error || requests.error)}</p>
      </div>
    );
  }

  const stockItems: InventoryItem[] = inventory.data?.items ?? [];
  const reqItems: ResourceRequest[] = requests.data?.items ?? [];

  return (
    <div style={{ display: 'grid', gap: 20 }}>
      <section>
        <h2>Shared Inventory ({stockItems.length})</h2>
        {stockItems.length === 0 ? (
          <div className="panel empty mp-empty"><p className="muted">No inventory items yet.</p></div>
        ) : (
          <div className="mp-table-wrap">
            <table className="mp-table">
              <thead>
                <tr>
                  <th>Resource</th>
                  <th>Quantity</th>
                  <th>Threshold</th>
                  <th>Location</th>
                </tr>
              </thead>
              <tbody>
                {stockItems.map((inv) => {
                  const name = typeof inv.resourceId === 'object' && inv.resourceId ? inv.resourceId.name : String(inv.resourceId);
                  return (
                    <tr key={inv._id}>
                      <td><strong>{name}</strong></td>
                      <td>{inv.quantity}</td>
                      <td>{inv.minThreshold}</td>
                      <td>{inv.location || '-'}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section>
        <h2>Inter-Service Resource Requests ({reqItems.length})</h2>
        {reqItems.length === 0 ? (
          <div className="panel empty mp-empty"><p className="muted">No resource requests from Adoption or Animal Rescue yet.</p></div>
        ) : (
          <div className="mp-table-wrap">
            <table className="mp-table">
              <thead>
                <tr>
                  <th>Requester</th>
                  <th>Mission</th>
                  <th>Priority</th>
                  <th>Status</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                {reqItems.map((req) => (
                  <tr key={req._id}>
                    <td>{req.requesterType} ({req.requesterId})</td>
                    <td>{req.rescueMissionId || '-'}</td>
                    <td><StatusBadge status={req.priority} /></td>
                    <td><StatusBadge status={req.status} /></td>
                    <td>{formatDate(req.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
