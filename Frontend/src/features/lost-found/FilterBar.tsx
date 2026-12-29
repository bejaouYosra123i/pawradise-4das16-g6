import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { DialogLayer, Popover } from '../../components/Overlay';

export type FilterValues = { tab: string; q: string; species: string; status: string; sort: string; view: string };
type Option = { value: string; label: string };
const tabs = ['All', 'Lost', 'Found', 'Urgent'];
const statuses: Option[] = ['Any', 'Open', 'Matched', 'Claimed', 'Recovered', 'Closed'].map((label, i) => ({ value: i ? label.toUpperCase() : '', label }));
const sorts: Option[] = [{ value: 'newest', label: 'Newest' }, { value: 'oldest', label: 'Oldest' }, { value: 'nearest', label: 'Nearest' }];

export function FilterIcon({ name }: { name: 'search' | 'grid' | 'map' | 'pin' | 'chevron' | 'close' | 'filter' }) {
  const paths = {
    search: <><circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 5 5"/></>,
    grid: <><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/></>,
    map: <><path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></>,
    pin: <><circle cx="12" cy="12" r="6"/><path d="M12 2v4m0 12v4M2 12h4m12 0h4"/></>,
    chevron: <path d="m6 9 6 6 6-6"/>, close: <path d="m6 6 12 12M18 6 6 18"/>,
    filter: <><path d="M3 6h18M6 12h12M9 18h6"/></>,
  };
  return <svg className="filter-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>;
}

export function Segmented({ label, value, options, onChange }: { label: string; value: string; options: { value: string; label: ReactNode }[]; onChange: (v: string) => void }) {
  const refs = useRef<(HTMLButtonElement | null)[]>([]);
  return <div className="filter-segmented" role="tablist" aria-label={label}>{options.map((option, i) => <button type="button" key={option.value} ref={el => { refs.current[i] = el; }} role="tab" aria-selected={value === option.value} tabIndex={value === option.value ? 0 : -1} onClick={() => onChange(option.value)} onKeyDown={e => {
    const next = e.key === 'ArrowRight' ? (i + 1) % options.length : e.key === 'ArrowLeft' ? (i + options.length - 1) % options.length : e.key === 'Home' ? 0 : e.key === 'End' ? options.length - 1 : -1;
    if (next >= 0) { e.preventDefault(); onChange(options[next].value); refs.current[next]?.focus(); }
  }}>{option.label}</button>)}</div>;
}

export function TogglePill({ selected, onClick, children }: { selected: boolean; onClick: () => void; children: ReactNode }) {
  return <button type="button" className="filter-pill" aria-pressed={selected} onClick={onClick}>{children}</button>;
}

export function Dropdown({ label, value, options, onChange }: { label: string; value: string; options: Option[]; onChange: (v: string) => void }) {
  const [open, setOpen] = useState(false), [active, setActive] = useState(0);
  const trigger = useRef<HTMLButtonElement>(null), items = useRef<(HTMLButtonElement | null)[]>([]), id = useId();
  const selected = Math.max(0, options.findIndex(o => o.value === value));
  useEffect(() => { if (open) items.current[active]?.focus(); }, [open, active]);
  function choose(i: number) { onChange(options[i].value); setOpen(false); trigger.current?.focus(); }
  return <div className="filter-dropdown">
    <button type="button" className="filter-control" ref={trigger} aria-label={`${label}: ${options[selected].label}`} aria-haspopup="listbox" aria-expanded={open} aria-controls={open ? id : undefined} onClick={() => { setActive(selected); setOpen(!open); }} onKeyDown={e => { if (e.key === 'ArrowDown' || e.key === 'ArrowUp') { e.preventDefault(); setActive(selected); setOpen(true); } }}>
      <span className="filter-prefix">{label}:</span> {options[selected].label}<FilterIcon name="chevron" />
    </button>
    {open && <Popover anchor={trigger} className="filter-options" role="listbox" label={label} id={id} onClose={() => setOpen(false)}>{options.map((o, i) => <button type="button" role="option" aria-selected={i === selected} key={o.value} tabIndex={i === active ? 0 : -1} ref={el => { items.current[i] = el; }} onClick={() => choose(i)} onKeyDown={e => {
      if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); setOpen(false); trigger.current?.focus(); }
      else if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Home' || e.key === 'End') { e.preventDefault(); setActive(e.key === 'Home' ? 0 : e.key === 'End' ? options.length - 1 : (i + (e.key === 'ArrowDown' ? 1 : options.length - 1)) % options.length); }
      else if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); choose(i); }
      else if (e.key === 'Tab') { setOpen(false); trigger.current?.focus(); }
    }}><span>{o.label}</span>{i === selected && <span aria-hidden="true">✓</span>}</button>)}</Popover>}
  </div>;
}

export function SearchInput({ value, onChange }: { value: string; onChange: (v: string) => void }) {
  return <div className="filter-search"><FilterIcon name="search"/><input aria-label="Search by city, name or breed" placeholder="Search by city, name or breed…" value={value} onChange={e => onChange(e.target.value)} />{value && <button type="button" aria-label="Clear search" onClick={() => onChange('')}><FilterIcon name="close"/></button>}</div>;
}

export function FilterBar({ value, counts, onChange, near, locating, onNear, onApply, onReset, locationMessage, first, last, total }: {
  value: FilterValues; counts: Record<string, number>; onChange: (v: Partial<FilterValues>) => void; near: boolean; locating: boolean; onNear: () => void; onApply: (v: Partial<FilterValues>, near: boolean) => void; onReset: () => void; locationMessage: string; first: number; last: number; total: number;
}) {
  const [sheet, setSheet] = useState(false), [draft, setDraft] = useState(value);
  const [draftNear, setDraftNear] = useState(near);
  const filterButton = useRef<HTMLButtonElement>(null);
  const active = [value.tab !== 'ALL' ? { label: tabs.find(t => t.toUpperCase() === value.tab) || value.tab, key: 'tab' as const, reset: 'ALL' } : null,
    value.species ? { label: value.species, key: 'species' as const, reset: '' } : null,
    value.status ? { label: statuses.find(o => o.value === value.status)?.label || value.status, key: 'status' as const, reset: '' } : null,
    value.sort !== 'newest' && value.sort !== 'nearest' ? { label: sorts.find(o => o.value === value.sort)?.label || value.sort, key: 'sort' as const, reset: 'newest' } : null].filter(x => x !== null);
  function controls(v: FilterValues, change: (v: Partial<FilterValues>) => void, nearActive = near, toggleNear = onNear) {
    return <><div className="filter-species">{[['Dog', '🐶'], ['Cat', '🐱']].map(([s, icon]) => <TogglePill key={s} selected={v.species === s} onClick={() => change({ species: v.species === s ? '' : s })}><span aria-hidden="true">{icon}</span>{s}</TogglePill>)}</div>
      <Dropdown label="Status" value={v.status} options={statuses} onChange={status => change({ status })}/>
      <Dropdown label="Sort" value={v.sort} options={nearActive ? sorts : sorts.slice(0, 2)} onChange={sort => change({ sort })}/>
      <TogglePill selected={nearActive} onClick={toggleNear}>{locating ? <span className="filter-spinner"/> : <FilterIcon name="pin"/>} Near me</TogglePill></>;
  }
  return <section className="filter-bar" aria-label="Report filters">
    <div className="filter-top"><Segmented label="Report type" value={value.tab} options={tabs.map(t => ({ value: t.toUpperCase(), label: <>{t}<span className="filter-count">{counts[t.toUpperCase()] || 0}</span></> }))} onChange={tab => onChange({ tab })}/>
      <div className="filter-view"><Segmented label="View mode" value={value.view} options={[{ value: 'grid', label: <><FilterIcon name="grid"/> Grid</> }, { value: 'map', label: <><FilterIcon name="map"/> Map</> }]} onChange={view => onChange({ view })}/></div></div>
    <div className="filter-controls"><SearchInput value={value.q} onChange={q => onChange({ q })}/><div className="desktop-filter-controls">{controls(value, onChange)}</div>
      <button ref={filterButton} type="button" className="mobile-filter-button filter-control" onClick={() => { setDraft(value); setDraftNear(near); setSheet(true); }}><FilterIcon name="filter"/> Filters {active.length + Number(near) > 0 && <span className="filter-count">{active.length + Number(near)}</span>}</button></div>
    {locationMessage && <p className="filter-message" role="status">{locationMessage}</p>}
    <div className="filter-bottom"><div className="active-filters">{(active.length > 0 || near) && <><span>Active</span>{active.map(a => <button type="button" className="active-chip" key={a.key} onClick={() => onChange({ [a.key]: a.reset })} aria-label={`Remove ${a.label} filter`}>{a.label}<FilterIcon name="close"/></button>)}{near && <button type="button" className="active-chip" onClick={onNear} aria-label="Remove Near me filter">Near me<FilterIcon name="close"/></button>}<button type="button" className="clear-filters" onClick={onReset}>Clear all</button></>}</div>
      <span className="filter-result-count">Showing {first}–{last} of {total}</span></div>
    {sheet && <DialogLayer className="sheet-layer" label="Filters" onClose={() => setSheet(false)}>
      <div className="filter-sheet"><header><h2>Filters</h2><button type="button" className="filter-control" aria-label="Close filters" onClick={() => { setSheet(false); }}><FilterIcon name="close"/></button></header>
        <Segmented label="Report type" value={draft.tab} options={tabs.map(t => ({ value: t.toUpperCase(), label: t }))} onChange={tab => setDraft(v => ({ ...v, tab }))}/>
        <div className="sheet-controls">{controls(draft, v => setDraft(old => ({ ...old, ...v })), draftNear, () => setDraftNear(!draftNear))}</div>
        <Segmented label="View mode" value={draft.view} options={[{ value: 'grid', label: 'Grid' }, { value: 'map', label: 'Map' }]} onChange={view => setDraft(v => ({ ...v, view }))}/>
        {locationMessage && <p role="status">{locationMessage}</p>}<button type="button" className="btn primary" onClick={() => { onApply(draft, draftNear); setSheet(false); }}>Apply</button>
      </div></DialogLayer>}
  </section>;
}
