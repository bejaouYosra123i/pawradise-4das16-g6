import { useEffect, useState, type ReactNode } from 'react';
import { NavLink } from 'react-router-dom';
import { StatusBadge } from '../../components/ui';
import { labelOf } from './labels';
import { money } from './logic';

export function ProductImage({ src, alt }: { src: string | null | undefined; alt: string }) {
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    setFailed(false);
  }, [src]);

  if (!src || failed) {
    return <span aria-hidden="true">🐾</span>;
  }

  return <img src={src} alt={alt} onError={() => setFailed(true)} />;
}

export function MpStatus({ value }: { value: string | null | undefined }) {
  return <StatusBadge status={value ?? ''} label={labelOf(value)} />;
}

export function Price({ value }: { value: number | string | null | undefined }) {
  return <strong className="mp-price">{money(value)}</strong>;
}

export function KpiCard({
  label,
  value,
  hint,
  icon,
}: {
  label: string;
  value: string | number;
  hint?: string;
  icon?: ReactNode;
}) {
  return (
    <article className="mp-kpi">
      <div className="mp-kpi-head">
        <span>{label}</span>
        {icon && <span className="mp-kpi-icon">{icon}</span>}
      </div>
      <strong>{value}</strong>
      {hint && <small>{hint}</small>}
    </article>
  );
}

export function SideNav({
  title,
  subtitle,
  items,
}: {
  title?: string;
  subtitle?: string;
  items: { to: string; label: string; end?: boolean; icon?: ReactNode }[];
}) {
  return (
    <nav className="mp-side" aria-label="Marketplace workspace">
      {title && (
        <div className="mp-side-brand">
          <strong>{title}</strong>
          {subtitle && <span>{subtitle}</span>}
        </div>
      )}
      {items.map((item) => (
        <NavLink key={item.to} to={item.to} end={item.end} className={({ isActive }) => (isActive ? 'active' : '')}>
          {item.icon}
          <span>{item.label}</span>
        </NavLink>
      ))}
    </nav>
  );
}

export function Dash({
  title,
  subtitle,
  nav,
  children,
}: {
  title?: string;
  subtitle?: string;
  nav: { to: string; label: string; end?: boolean; icon?: ReactNode }[];
  children: ReactNode;
}) {
  return (
    <div className="mp-dash">
      <SideNav title={title} subtitle={subtitle} items={nav} />
      <div className="mp-dash-main">{children}</div>
    </div>
  );
}

export function SkeletonGrid({ count = 8 }: { count?: number }) {
  return (
    <div className="mp-grid" aria-hidden="true">
      {Array.from({ length: count }, (_, index) => (
        <article key={index} className="mp-card mp-skel loading">
          <div className="mp-photo" />
          <div className="mp-skel-line" />
          <div className="mp-skel-line short" />
        </article>
      ))}
    </div>
  );
}

export function Empty({ title, text, action }: { title: string; text: string; action?: ReactNode }) {
  return (
    <div className="panel empty mp-empty">
      <h2>{title}</h2>
      <p className="muted">{text}</p>
      {action}
    </div>
  );
}

export function Guard({
  allowed,
  title,
  text,
  action,
  children,
}: {
  allowed: boolean;
  title: string;
  text: string;
  action?: ReactNode;
  children: ReactNode;
}) {
  if (!allowed) {
    return (
      <div className="panel error" role="alert">
        <h2>{title}</h2>
        <p>{text}</p>
        {action}
      </div>
    );
  }
  return <>{children}</>;
}
