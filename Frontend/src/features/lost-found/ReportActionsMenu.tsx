import { useEffect, useRef, useState } from 'react';
import { Popover } from '../../components/Overlay';
import { useCurrentUser } from '../../hooks/useCurrentUser';
import type { Report } from '../../api/lostFound';
import { en } from '../../i18n/en';

export default function ReportActionsMenu({ report, onEdit, onDelete }: { report: Report; onEdit: () => void; onDelete: () => void }) {
  const [open, setOpen] = useState(false);
  const trigger = useRef<HTMLButtonElement>(null), content = useRef<HTMLDivElement>(null);
  useEffect(() => { if (open) content.current?.querySelector('button')?.focus(); }, [open]);
  const user = useCurrentUser();
  const canEdit = !['CLOSED', 'RECOVERED'].includes(report.status) &&
    (user.staff || (!!user.userId && user.userId === report.reporterId));
  if (!canEdit && !user.staff) return null;
  function run(action: () => void) { trigger.current?.focus(); setOpen(false); action(); }
  return <div className="compact-menu" onClick={e => e.stopPropagation()}>
    <button type="button" ref={trigger} className="card-menu-trigger" aria-label={en.common.more} aria-expanded={open} aria-haspopup="menu" onClick={() => setOpen(!open)}>···</button>
    {open && <Popover anchor={trigger} className="card-menu-popover" align="end" role="menu" onClose={() => setOpen(false)}>
      <div ref={content} onKeyDown={e => {
        if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
          e.preventDefault();
          const items = Array.from(e.currentTarget.querySelectorAll('button')), index = items.indexOf(document.activeElement as HTMLButtonElement);
          items[(index + (e.key === 'ArrowDown' ? 1 : items.length - 1)) % items.length]?.focus();
        }
        if (e.key === 'Tab') { setOpen(false); trigger.current?.focus(); }
      }}>
        {canEdit && <button type="button" role="menuitem" onClick={() => run(onEdit)}>{en.lost.edit}</button>}
        {user.staff && <button type="button" role="menuitem" onClick={() => run(onDelete)}>{en.lost.delete}</button>}
      </div>
    </Popover>}
  </div>;
}
