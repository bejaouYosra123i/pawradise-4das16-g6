import { useState, type FormEvent, type ReactNode } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { donationsApi as api, type AdoptionListing, type Campaign, type Resource, type ResourceCategory, type ResourceInventory, type ResourceRequest, type Sponsorship } from '../../api/donations';
import { useAuth } from '../../auth/AuthProvider';
import { DataState, Field, Modal, PageHeader, ProgressBar, Toast } from '../../components/ui';
import '../lost-found/LostFoundList.css';
import '../vetcare/vetcare.css';
import './donations.css';

type Values = Record<string, string>;
type Tab = 'campaigns' | 'sponsorships' | 'resources' | 'requests';
type DonorFields = { firstName: string; lastName: string; email: string };

function Form({ title, description, submitLabel, children, run, onClose, onDone, ready = true }: {
  title: string; description?: string; submitLabel: string; children: ReactNode;
  run: (values: Values) => Promise<unknown>; onClose: () => void; onDone: () => void; ready?: boolean;
}) {
  const save = useMutation({ mutationFn: run, onSuccess: onDone });
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    save.mutate(Object.fromEntries(new FormData(e.currentTarget)) as Values);
  };
  return <Modal title={title} onClose={onClose} confirmClose>
    <form className="vet-form" onSubmit={submit}>
      {description && <p className="vet-form-intro">{description} <span>Fields marked * are required.</span></p>}
      <div className="vet-form-fields">{children}</div>
      {save.isError && <p className="filter-message vet-form-error" role="alert">{save.error.message}</p>}
      <footer className="vet-form-footer"><button className="btn primary vet-submit" disabled={save.isPending || !ready}>{save.isPending ? 'Saving…' : submitLabel}</button></footer>
    </form>
  </Modal>;
}

const idOf = (value: string | { _id: string } | undefined) => typeof value === 'string' ? value : value?._id ?? '';
const labelOf = (value: string) => value.replaceAll('_', ' ').toLowerCase().replace(/^./, first => first.toUpperCase());
const animalLabel = (id: string) => `Animal ${id}`;

function AnimalDonorFields({ email }: { email: string }) {
  return <>
    <Field label="First name" required><input name="firstName" autoComplete="given-name" required /></Field>
    <Field label="Last name" required><input name="lastName" autoComplete="family-name" required /></Field>
    <Field label="Email" required><input name="email" type="email" autoComplete="email" defaultValue={email} required /></Field>
  </>;
}

function DataPanel<T>({ query, items, title, text, retry, action }: {
  query: { isLoading: boolean; isError: boolean; error: Error | null; refetch: () => Promise<unknown> };
  items: T[]; title: string; text: string; retry: () => void; action?: ReactNode;
}) {
  return <DataState loading={query.isLoading} error={query.error?.message} empty={!query.isLoading && !query.isError && items.length === 0}
    onRetry={retry} emptyTitle={title} emptyText={text} action={action} />;
}

export default function DonationsPage() {
  const auth = useAuth();
  const qc = useQueryClient();
  const [tab, setTab] = useState<Tab>('campaigns');
  const [creatingCampaign, setCreatingCampaign] = useState(false);
  const [giving, setGiving] = useState<Campaign | null>(null);
  const [sponsoring, setSponsoring] = useState(false);
  const [addingCategory, setAddingCategory] = useState(false);
  const [addingResource, setAddingResource] = useState(false);
  const [addingStock, setAddingStock] = useState(false);
  const [requesting, setRequesting] = useState(false);
  const [decision, setDecision] = useState<{ request: ResourceRequest; status: 'APPROVED' | 'REJECTED' } | null>(null);
  const [message, setMessage] = useState('');
  const isAdmin = auth.hasRole('ADMIN', 'DONATION_ADMIN');
  const canPost = auth.authenticated && (isAdmin || auth.hasRole('USER'));

  const campaigns = useQuery({ queryKey: ['donation-campaigns'], queryFn: api.campaigns, enabled: auth.authenticated && tab === 'campaigns' });
  const sponsorships = useQuery({ queryKey: ['donation-sponsorships'], queryFn: api.sponsorships, enabled: auth.authenticated && tab === 'sponsorships' });
  const animals = useQuery({ queryKey: ['donation-available-animals'], queryFn: api.animals, enabled: auth.authenticated && sponsoring });
  const categories = useQuery({ queryKey: ['donation-categories'], queryFn: api.categories, enabled: auth.authenticated && tab === 'resources' });
  const resources = useQuery({ queryKey: ['donation-resources'], queryFn: api.resources, enabled: auth.authenticated && (tab === 'resources' || tab === 'requests') });
  const inventory = useQuery({ queryKey: ['donation-inventory'], queryFn: api.inventory, enabled: auth.authenticated && tab === 'resources' });
  const requests = useQuery({ queryKey: ['donation-requests'], queryFn: api.requests, enabled: auth.authenticated && tab === 'requests' });

  const refresh = (...keys: string[]) => keys.forEach(key => { void qc.invalidateQueries({ queryKey: [key] }); });
  const finish = (text: string, ...keys: string[]) => {
    setCreatingCampaign(false); setGiving(null); setSponsoring(false); setAddingCategory(false); setAddingResource(false);
    setAddingStock(false); setRequesting(false); setDecision(null); setMessage(text); refresh(...keys);
  };
  const openCampaign = (campaign: Campaign) => campaign.status === 'ACTIVE' && new Date(campaign.endDate) >= new Date();
  const campaignRows: Campaign[] = campaigns.data ?? [];
  const sponsorshipRows: Sponsorship[] = sponsorships.data ?? [];
  const categoryRows: ResourceCategory[] = categories.data ?? [];
  const resourceRows: Resource[] = resources.data ?? [];
  const inventoryRows: ResourceInventory[] = inventory.data ?? [];
  const requestRows: ResourceRequest[] = requests.data ?? [];
  const availableAnimals: AdoptionListing[] = animals.data ?? [];
  const categoryName = (categoryId: string | ResourceCategory) => typeof categoryId === 'string' ? categoryRows.find(category => category._id === categoryId)?.name ?? 'Category' : categoryId.name;
  const resourceName = (resourceId: string | Resource) => typeof resourceId === 'string' ? resourceRows.find(resource => resource._id === resourceId)?.name ?? 'Resource' : resourceId.name;
  const stockFor = (resourceId: string) => inventoryRows.find(stock => idOf(stock.resourceId) === resourceId);
  const sponsor = (v: Values) => api.sponsorAnimal({ firstName: v.firstName, lastName: v.lastName, email: v.email, userId: auth.userId, animalId: v.animalId, amount: Number(v.amount), frequency: v.frequency as Sponsorship['frequency'] });
  const stockSave = (v: Values) => {
    const body = { resourceId: v.resourceId, quantity: Number(v.quantity), minThreshold: Number(v.minThreshold), location: v.location || undefined };
    const existing = stockFor(v.resourceId);
    return existing ? api.updateInventory(existing._id, body) : api.createInventory(body);
  };
  const decide = (v: Values) => api.decideRequest(decision!.request._id, {
    status: decision!.status,
    decision: { decidedBy: auth.userId ?? auth.name ?? 'ADMIN', decidedAt: new Date().toISOString(), reason: v.reason },
  });

  if (!auth.authenticated) return <section className="module lost-found-page donations-page"><PageHeader eyebrow="PAWRADISE · Services" title="Donations & Resources" description="Support campaigns and help provide essential supplies."/><section className="panel empty"><h2>Sign in to continue</h2><p>Sign in to browse campaigns, sponsorships and community resources.</p><button className="btn primary" onClick={auth.login}>Sign in</button></section></section>;

  return <section className="module lost-found-page donations-page">
    <PageHeader eyebrow="PAWRADISE · Services" title="Donations & Resources" description="Support campaigns and help provide essential supplies."
      action={tab === 'campaigns' && isAdmin ? <button className="btn primary" onClick={() => setCreatingCampaign(true)}>New campaign</button> : undefined} />

    <div className="filter-bar donations-toolbar"><div className="filter-controls"><div className="filter-segmented" role="tablist" aria-label="Donation sections">
      {([['campaigns', 'Campaigns'], ['sponsorships', 'Sponsorships'], ['resources', 'Resources'], ['requests', 'Requests']] as [Tab, string][]).map(([id, name]) =>
        <button type="button" role="tab" aria-selected={tab === id} key={id} onClick={() => setTab(id)}>{name}</button>)}
    </div>
    {tab === 'sponsorships' && canPost && <button className="btn primary" onClick={() => setSponsoring(true)}>Sponsor an animal</button>}
    {tab === 'resources' && isAdmin && <div className="donations-admin-actions"><button className="btn secondary" onClick={() => setAddingCategory(true)}>Add category</button><button className="btn secondary" disabled={!categoryRows.length} onClick={() => setAddingResource(true)}>Add resource</button><button className="btn primary" disabled={!resourceRows.length} onClick={() => setAddingStock(true)}>Add stock</button></div>}
    {tab === 'requests' && canPost && <button className="btn primary" onClick={() => setRequesting(true)}>Create request</button>}
    </div></div>

    {tab === 'campaigns' && (campaigns.isLoading || campaigns.isError || campaignRows.length === 0
      ? <DataPanel query={campaigns} items={campaignRows} title="No campaigns yet" text="An administrator can create the first campaign." retry={() => void campaigns.refetch()} action={isAdmin ? <button className="btn primary" onClick={() => setCreatingCampaign(true)}>New campaign</button> : undefined}/>
      : <div className="report-grid">{campaignRows.map(campaign => <article className="compact-card" key={campaign._id}><div className="pet-card-body">
        <div className="card-title-row"><span className="donation-symbol">♥</span><h2>{campaign.title}</h2></div><p className="card-description">{campaign.description || 'Fundraising campaign'}</p>
        <ProgressBar value={campaign.currentAmount} max={campaign.goalAmount} label={`${campaign.currentAmount} / ${campaign.goalAmount} ${campaign.currency}`}/>
        <p className="card-description">Ends {new Date(campaign.endDate).toLocaleDateString('en-GB', { dateStyle: 'medium' })}</p>
        {openCampaign(campaign) && canPost && <div className="vet-actions"><button className="card-details" onClick={() => setGiving(campaign)}>Donate</button></div>}
      </div></article>)}</div>)}

    {tab === 'sponsorships' && (sponsorships.isLoading || sponsorships.isError || sponsorshipRows.length === 0
      ? <DataPanel query={sponsorships} items={sponsorshipRows} title="No sponsorships yet" text="Sponsor an available animal to start a recurring or one-time contribution." retry={() => void sponsorships.refetch()} action={canPost ? <button className="btn primary" onClick={() => setSponsoring(true)}>Sponsor an animal</button> : undefined}/>
      : <div className="report-grid">{sponsorshipRows.map(item => <article className="compact-card" key={item._id}><div className="pet-card-body">
        <div className="card-title-row"><span className="donation-symbol">♥</span><h2>{item.targetType === 'ANIMAL' ? animalLabel(item.animalId ?? '') : 'Organization sponsorship'}</h2></div>
        <p className="card-description">{item.amount} {item.currency ?? 'TND'} · {labelOf(item.frequency)}</p><div className="card-footer"><span className={`vet-status ${item.status.toLowerCase()}`}>{labelOf(item.status)}</span></div>
      </div></article>)}</div>)}

    {tab === 'resources' && (categories.isLoading || resources.isLoading || inventory.isLoading || categories.isError || resources.isError || inventory.isError
      ? <DataState loading={categories.isLoading || resources.isLoading || inventory.isLoading} error={categories.error?.message ?? resources.error?.message ?? inventory.error?.message} empty={false} onRetry={() => { void categories.refetch(); void resources.refetch(); void inventory.refetch(); }}/>
      : categoryRows.length === 0 && resourceRows.length === 0
        ? <DataState loading={false} empty onRetry={() => { void categories.refetch(); void resources.refetch(); void inventory.refetch(); }} emptyTitle="No resources have been added" emptyText="An administrator can add resource categories and stock." action={isAdmin ? <button className="btn primary" onClick={() => setAddingCategory(true)}>Add category</button> : undefined}/>
        : <div className="donations-resource-layout">
          <section className="donations-resource-section"><div className="donations-section-heading"><div><span className="eyebrow">INVENTORY</span><h2>Resource stock</h2></div><span>{resourceRows.length} resources</span></div>
            {resourceRows.length === 0 ? <div className="panel empty"><h3>No resources yet</h3><p>Add a resource to begin tracking stock.</p>{isAdmin && categoryRows.length > 0 && <button className="btn secondary" onClick={() => setAddingResource(true)}>Add resource</button>}</div> : <div className="report-grid">{resourceRows.map(resource => { const stock = stockFor(resource._id); const low = !!stock && stock.quantity < stock.minThreshold; return <article key={resource._id} className={`compact-card ${low ? 'urgent-card' : ''}`}><div className="pet-card-body">
              <div className="card-title-row"><span className="donation-symbol">✚</span><h2>{resource.name}</h2></div><p className="card-description">{categoryName(resource.categoryId)}{resource.description ? ` · ${resource.description}` : ''}</p>
              <div className="donation-stock-line"><strong>{stock?.quantity ?? 0}</strong><span>{resource.unit || 'units'} in stock</span></div>{stock && <p className="card-description">Minimum: {stock.minThreshold}{stock.location ? ` · ${stock.location}` : ''}</p>}
              {low && <span className="donation-low-stock">Low stock</span>}
            </div></article>; })}</div>}
          </section>
          <section className="donations-resource-section"><div className="donations-section-heading"><div><span className="eyebrow">CATEGORIES</span><h2>Resource categories</h2></div><span>{categoryRows.length} categories</span></div>
            {categoryRows.length ? <div className="donations-category-list">{categoryRows.map(category => <article className="donations-category" key={category._id}><span className="donation-category-icon">▦</span><div><strong>{category.name}</strong><small>{category.description || 'Resource category'}</small></div></article>)}</div> : <p className="muted">No categories created yet.</p>}
          </section>
        </div>)}

    {tab === 'requests' && (requests.isLoading || requests.isError || requestRows.length === 0
      ? <DataPanel query={requests} items={requestRows} title="No resource requests" text="Create a request when a shelter or rescue team needs supplies." retry={() => void requests.refetch()} action={canPost ? <button className="btn primary" onClick={() => setRequesting(true)}>Create request</button> : undefined}/>
      : <div className="report-grid">{requestRows.map(item => <article className="compact-card" key={item._id}><div className="pet-card-body">
        <div className="card-title-row"><span className="donation-symbol">▤</span><h2>{labelOf(item.requesterType)} · {item.requesterId}</h2></div>
        <p className="card-description">{item.items.map(line => `${resourceName(line.resourceId)} × ${line.quantity}`).join(' · ')}</p>{item.note && <p className="card-description">{item.note}</p>}
        <div className="card-footer"><span className={`vet-status ${item.status.toLowerCase()}`}>{labelOf(item.status)}</span><span className={`donation-priority ${item.priority.toLowerCase()}`}>{labelOf(item.priority)} priority</span></div>
        {item.decision?.reason && <p className="card-description donation-decision">Decision: {item.decision.reason}</p>}
        {isAdmin && item.status === 'PENDING' && <div className="vet-actions"><button className="card-details" onClick={() => setDecision({ request: item, status: 'APPROVED' })}>Approve</button><button className="card-details donation-reject" onClick={() => setDecision({ request: item, status: 'REJECTED' })}>Reject</button></div>}
      </div></article>)}</div>)}

    {creatingCampaign && <Form title="New campaign" description="Create a fundraising campaign for a shelter." submitLabel="Create campaign" onClose={() => setCreatingCampaign(false)} onDone={() => finish('Campaign created', 'donation-campaigns')}
      run={v => api.createCampaign({ title: v.title, description: v.description, goalAmount: Number(v.goalAmount), endDate: new Date(`${v.endDate}T23:59:59`).toISOString(), shelterId: v.shelterId })}>
      <Field label="Title" required><input name="title" required /></Field><Field label="Description"><input name="description" /></Field>
      <Field label="Goal (TND)" required><input name="goalAmount" type="number" min="1" required /></Field><Field label="End date" required><input name="endDate" type="date" required /></Field><Field label="Shelter ID" required><input name="shelterId" defaultValue="1" required /></Field>
    </Form>}
    {giving && <Form title={`Donate to ${giving.title}`} description="Your contribution supports this campaign." submitLabel="Donate" onClose={() => setGiving(null)} onDone={() => finish('Thank you for your donation', 'donation-campaigns')}
      run={v => api.donate(giving._id, { firstName: v.firstName, lastName: v.lastName, email: v.email, amount: Number(v.amount), userId: auth.userId })}>
      <AnimalDonorFields email={auth.email ?? ''}/><Field label="Amount (TND)" required><input name="amount" type="number" min="1" required /></Field>
    </Form>}
    {sponsoring && <Form title="Sponsor an animal" description="Choose an available animal and set your contribution." submitLabel="Start sponsorship" ready={!animals.isLoading && !animals.isError && !!animals.data?.length} onClose={() => setSponsoring(false)} onDone={() => finish('Animal sponsorship created', 'donation-sponsorships')}
      run={sponsor}>
      {animals.isLoading ? <p>Loading available animals…</p> : animals.isError ? <p className="filter-message" role="alert">{animals.error.message}</p> : availableAnimals.length ? <Field label="Available animal" required><select name="animalId" required defaultValue=""><option value="" disabled>Select an animal</option>{availableAnimals.map(animal => <option key={animal.idAnimal} value={animal.idAnimal}>{animalLabel(String(animal.idAnimal))}</option>)}</select></Field> : <p className="muted">There are no available animals to sponsor right now.</p>}
      <Field label="Amount (TND)" required><input name="amount" type="number" min="1" required /></Field><Field label="Frequency" required><select name="frequency" defaultValue="MONTHLY" required><option value="ONE_TIME">One time</option><option value="MONTHLY">Monthly</option><option value="YEARLY">Yearly</option></select></Field><AnimalDonorFields email={auth.email ?? ''}/>
    </Form>}
    {addingCategory && <Form title="Add resource category" description="Group related supplies so stock is easier to manage." submitLabel="Add category" onClose={() => setAddingCategory(false)} onDone={() => finish('Resource category added', 'donation-categories')}
      run={v => api.createCategory({ name: v.name, description: v.description || undefined })}><Field label="Name" required><input name="name" required /></Field><Field label="Description"><input name="description" /></Field></Form>}
    {addingResource && <Form title="Add resource" description="Add a supply item to the resource catalog." submitLabel="Add resource" onClose={() => setAddingResource(false)} onDone={() => finish('Resource added', 'donation-resources')}
      run={v => api.createResource({ name: v.name, description: v.description || undefined, categoryId: v.categoryId, unit: v.unit || undefined, active: true })}><Field label="Name" required><input name="name" required /></Field><Field label="Category" required><select name="categoryId" required>{categoryRows.map(category => <option key={category._id} value={category._id}>{category.name}</option>)}</select></Field><Field label="Description"><input name="description" /></Field><Field label="Unit"><input name="unit" placeholder="e.g. kg, box, item" /></Field></Form>}
    {addingStock && <Form title="Add or update stock" description="Set the current quantity and low-stock threshold." submitLabel="Save stock" onClose={() => setAddingStock(false)} onDone={() => finish('Resource stock saved', 'donation-inventory')}
      run={stockSave}><Field label="Resource" required><select name="resourceId" required>{resourceRows.map(resource => <option key={resource._id} value={resource._id}>{resource.name}</option>)}</select></Field><Field label="Quantity" required><input name="quantity" type="number" min="0" required /></Field><Field label="Minimum threshold" required><input name="minThreshold" type="number" min="0" defaultValue="0" required /></Field><Field label="Location"><input name="location" /></Field></Form>}
    {requesting && <Form title="Create resource request" description="Tell us who needs supplies and what is required." submitLabel="Send request" ready={!resources.isLoading && !resources.isError && resourceRows.length > 0} onClose={() => setRequesting(false)} onDone={() => finish('Resource request sent', 'donation-requests')}
      run={v => api.createRequest({ requesterType: v.requesterType as ResourceRequest['requesterType'], requesterId: v.requesterId, items: [{ resourceId: v.resourceId, quantity: Number(v.quantity) }], priority: v.priority as ResourceRequest['priority'], note: v.note || undefined })}>
      {resources.isLoading ? <p>Loading resources…</p> : resources.isError ? <p className="filter-message" role="alert">{resources.error.message}</p> : !resourceRows.length ? <p className="muted">No resources are available for requests yet.</p> : <><Field label="Requester type" required><select name="requesterType" required><option value="SHELTER">Shelter</option><option value="RESCUE_TEAM">Rescue team</option></select></Field><Field label="Requester ID" required><input name="requesterId" required /></Field><Field label="Resource" required><select name="resourceId" required>{resourceRows.map(resource => <option key={resource._id} value={resource._id}>{resource.name}</option>)}</select></Field><Field label="Quantity" required><input name="quantity" type="number" min="1" required /></Field><Field label="Priority" required><select name="priority" defaultValue="NORMAL" required><option value="LOW">Low</option><option value="NORMAL">Normal</option><option value="HIGH">High</option><option value="URGENT">Urgent</option></select></Field><Field label="Note"><input name="note" /></Field></>}
    </Form>}
    {decision && <Form title={`${decision.status === 'APPROVED' ? 'Approve' : 'Reject'} resource request`} description={`Add a decision note for request ${decision.request._id}.`} submitLabel={decision.status === 'APPROVED' ? 'Approve request' : 'Reject request'} onClose={() => setDecision(null)} onDone={() => finish(`Request ${decision.status.toLowerCase()}`, 'donation-requests')}
      run={decide}><Field label="Reason"><input name="reason" /></Field></Form>}
    {message && <Toast message={message} onClose={() => setMessage('')} />}
  </section>;
}
