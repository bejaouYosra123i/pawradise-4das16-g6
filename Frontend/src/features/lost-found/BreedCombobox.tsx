import { useId, useRef, useState } from 'react';
import { Popover } from '../../components/Overlay';

export default function BreedCombobox({ value, options, disabled, onChange }: {
  value: string; options: string[]; disabled: boolean; onChange: (value: string) => void;
}) {
  const input = useRef<HTMLInputElement>(null), id = useId();
  const [open, setOpen] = useState(false), [query, setQuery] = useState(''), [active, setActive] = useState(0);
  const matches = options.filter(option => option.toLowerCase().includes(query.toLowerCase()));
  function choose(option: string) { onChange(option); setOpen(false); setQuery(''); }
  return <label className="form-field">Breed
    <input ref={input} role="combobox" aria-autocomplete="list" aria-expanded={open} aria-controls={open ? id : undefined}
      aria-activedescendant={open && matches[active] ? `${id}-${active}` : undefined}
      disabled={disabled} placeholder="Select a breed" value={open ? query : value}
      onFocus={() => { setOpen(true); setQuery(''); setActive(0); }}
      onClick={() => { if (!open) { setOpen(true); setQuery(''); setActive(0); } }}
      onChange={e => { setQuery(e.target.value); setActive(0); setOpen(true); }}
      onBlur={() => setOpen(false)}
      onKeyDown={e => {
        if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
          e.preventDefault(); setOpen(true);
          setActive(i => matches.length ? (i + (e.key === 'ArrowDown' ? 1 : matches.length - 1)) % matches.length : 0);
        } else if (e.key === 'Enter' && open && matches[active]) { e.preventDefault(); choose(matches[active]); }
        else if (e.key === 'Escape' || e.key === 'Tab') setOpen(false);
      }}/>
    {open && !disabled && <Popover anchor={input} matchWidth className="breed-options" role="listbox" label="Breeds" id={id} onClose={() => setOpen(false)}>
      {matches.length ? matches.map((option, i) => <button type="button" role="option" id={`${id}-${i}`} key={option}
        tabIndex={-1} aria-selected={value === option} className={i === active ? 'active-option' : ''}
        onMouseDown={e => e.preventDefault()} onMouseEnter={() => setActive(i)} onClick={() => choose(option)}>{option}</button>) : <span>No matching breeds</span>}
    </Popover>}
  </label>;
}
