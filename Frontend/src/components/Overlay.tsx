import { useLayoutEffect, useRef, type ReactNode, type RefObject } from 'react';
import { createPortal } from 'react-dom';

const dialogs: symbol[] = [];
let previousOverflow = '';

export function DialogLayer({ children, onClose, className = '', label }: {
  children: ReactNode; onClose: () => void; className?: string; label: string;
}) {
  const panel = useRef<HTMLElement>(null), close = useRef(onClose);
  close.current = onClose;
  useLayoutEffect(() => {
    const token = Symbol(), trigger = document.activeElement as HTMLElement | null;
    if (!dialogs.length) { previousOverflow = document.body.style.overflow; document.body.style.overflow = 'hidden'; }
    dialogs.push(token);
    const focusable = () => Array.from(panel.current?.querySelectorAll<HTMLElement>('a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex="0"]') || [])
      .filter(el => !el.closest('[hidden]') && el.getClientRects().length > 0);
    focusable()[0]?.focus();
    const key = (e: KeyboardEvent) => {
      if (dialogs.at(-1) !== token || e.defaultPrevented) return;
      if (e.key === 'Escape') { e.preventDefault(); close.current(); }
      if (e.key === 'Tab') {
        const items = focusable(), first = items[0], last = items.at(-1);
        if (!first) { e.preventDefault(); panel.current?.focus(); }
        else if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last?.focus(); }
        else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
      }
    };
    document.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('keydown', key);
      const i = dialogs.indexOf(token); if (i >= 0) dialogs.splice(i, 1);
      if (!dialogs.length) document.body.style.overflow = previousOverflow;
      if (trigger?.isConnected) trigger.focus({ preventScroll: true });
    };
  }, []);
  return createPortal(<div className={`overlay-backdrop ${className}`} onMouseDown={e => { if (e.target === e.currentTarget) onClose(); }}>
    <section ref={panel} className="overlay-panel" role="dialog" aria-modal="true" aria-label={label} tabIndex={-1}>{children}</section>
  </div>, document.body);
}

export function Popover({ anchor, children, onClose, className, align = 'start', role, label, id, matchWidth = false }: {
  anchor: RefObject<HTMLElement>; children: ReactNode; onClose: () => void; className: string;
  align?: 'start' | 'end'; role?: string; label?: string; id?: string; matchWidth?: boolean;
}) {
  const box = useRef<HTMLDivElement>(null), close = useRef(onClose);
  close.current = onClose;
  useLayoutEffect(() => {
    const position = () => {
      if (!anchor.current || !box.current) return;
      const a = anchor.current.getBoundingClientRect();
      if (matchWidth) box.current.style.width = `${a.width}px`;
      const b = box.current.getBoundingClientRect();
      const left = Math.max(8, Math.min(align === 'end' ? a.right - b.width : a.left, window.innerWidth - b.width - 8));
      const top = a.bottom + b.height + 6 <= window.innerHeight ? a.bottom + 6 : Math.max(8, a.top - b.height - 6);
      Object.assign(box.current.style, { left: `${left + window.scrollX}px`, top: `${top + window.scrollY}px`, visibility: 'visible' });
    };
    const outside = (e: PointerEvent) => { if (!anchor.current?.contains(e.target as Node) && !box.current?.contains(e.target as Node)) close.current(); };
    const escape = (e: KeyboardEvent) => { if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); close.current(); anchor.current?.focus(); } };
    position();
    window.addEventListener('resize', position); window.addEventListener('scroll', position, true);
    document.addEventListener('pointerdown', outside); document.addEventListener('keydown', escape, true);
    return () => {
      window.removeEventListener('resize', position); window.removeEventListener('scroll', position, true);
      document.removeEventListener('pointerdown', outside); document.removeEventListener('keydown', escape, true);
    };
  }, [anchor, align, matchWidth]);
  const inDialog = !!anchor.current?.closest('[role=dialog]');
  return createPortal(<div ref={box} id={id} role={role} aria-label={label} className={`portal-popover ${inDialog ? 'dialog-popover' : ''} ${className}`} style={{ visibility: 'hidden' }}>{children}</div>, document.body);
}
