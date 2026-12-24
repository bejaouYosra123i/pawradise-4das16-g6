import { useState } from 'react';
import { Empty } from './parts';

export type ChartPoint = { label: string; value: number; hint?: string };

/** Graphique SVG interactif en barres/aire avec infobulle au survol */
export function InteractiveBarChart({
  points,
  caption,
  unit = '',
}: {
  points: ChartPoint[];
  caption: string;
  unit?: string;
}) {
  const [hovered, setHovered] = useState<number | null>(null);

  if (!points.length) {
    return <Empty title="Pas encore de donnees" text="Le graphique se remplira avec les reponses du serveur." />;
  }

  const max = Math.max(1, ...points.map((p) => p.value));
  const width = Math.max(480, points.length * 64);
  const height = 210;
  const padTop = 26;
  const padBottom = 34;
  const padLeft = 16;
  const padRight = 16;
  const chartW = width - padLeft - padRight;
  const chartH = height - padTop - padBottom;
  const step = chartW / points.length;
  const barW = Math.min(38, step * 0.56);

  return (
    <figure className="mp-chart-wrap">
      <div className="mp-chart-header">
        <figcaption>{caption}</figcaption>
        {hovered !== null && points[hovered] && (
          <span className="mp-chart-tooltip-pill">
            {points[hovered].label} :{' '}
            <strong>
              {points[hovered].value.toLocaleString('fr-TN', { maximumFractionDigits: 3 })}
              {unit ? ` ${unit}` : ''}
            </strong>
          </span>
        )}
      </div>

      <div className="mp-svg-scroll">
        <svg viewBox={`0 0 ${width} ${height}`} className="mp-svg-chart" role="img" aria-label={caption}>
          <defs>
            <linearGradient id="mpBarGrad" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#ed6200" />
              <stop offset="100%" stopColor="#b94500" />
            </linearGradient>
          </defs>

          {[0.25, 0.5, 0.75, 1].map((ratio) => {
            const y = padTop + chartH * (1 - ratio);
            return (
              <line
                key={ratio}
                x1={padLeft}
                x2={width - padRight}
                y1={y}
                y2={y}
                stroke="#e6ebf2"
                strokeDasharray="4 4"
              />
            );
          })}

          {points.map((point, index) => {
            const barH = Math.max(6, (point.value / max) * chartH);
            const x = padLeft + index * step + (step - barW) / 2;
            const y = padTop + chartH - barH;
            const isActive = hovered === index;
            const shortLabel = point.label.length > 10 ? `${point.label.slice(0, 9)}…` : point.label.length === 10 && point.label[4] === '-' ? point.label.slice(5) : point.label;

            return (
              <g
                key={point.label}
                onMouseEnter={() => setHovered(index)}
                onMouseLeave={() => setHovered(null)}
                style={{ cursor: 'pointer' }}
              >
                <rect
                  x={x}
                  y={y}
                  width={barW}
                  height={barH}
                  rx={8}
                  fill="url(#mpBarGrad)"
                  opacity={hovered === null || isActive ? 1 : 0.45}
                />
                {isActive && (
                  <text
                    x={x + barW / 2}
                    y={y - 7}
                    textAnchor="middle"
                    fontSize="11.5"
                    fontWeight="700"
                    fill="#361b17"
                  >
                    {point.value.toLocaleString('fr-TN', { maximumFractionDigits: 2 })}
                  </text>
                )}
                <text
                  x={x + barW / 2}
                  y={height - 10}
                  textAnchor="middle"
                  fontSize="11.5"
                  fontWeight={isActive ? '700' : '500'}
                  fill={isActive ? '#b94500' : '#5c6b7e'}
                >
                  {shortLabel}
                </text>
              </g>
            );
          })}
        </svg>
      </div>
    </figure>
  );
}

/** Repartition horizontale elegante pour statuts ou categories */
export function DistributionPanel({
  title,
  items,
}: {
  title: string;
  items: { label: string; count: number; color: string }[];
}) {
  const total = items.reduce((sum, item) => sum + item.count, 0);

  return (
    <section className="mp-chart-wrap">
      <div className="mp-chart-header">
        <figcaption>{title}</figcaption>
        <span className="muted" style={{ fontSize: 13 }}>
          Total : <strong>{total}</strong>
        </span>
      </div>

      {total === 0 ? (
        <p className="muted" style={{ margin: 0 }}>
          Aucune donnee disponible.
        </p>
      ) : (
        <div className="mp-dist-list">
          {items.map((item) => {
            const pct = Math.round((item.count / total) * 100);
            return (
              <div key={item.label} className="mp-dist-row">
                <div className="mp-dist-labels">
                  <span>{item.label}</span>
                  <strong>
                    {item.count} ({pct}%)
                  </strong>
                </div>
                <div className="mp-dist-track">
                  <span style={{ width: `${Math.max(4, pct)}%`, background: item.color }} />
                </div>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
}
