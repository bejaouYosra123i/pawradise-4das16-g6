import type { ReactNode } from 'react';

export function ScoreGauge({ score }: { score: number }) {
  const value = Math.max(0, Math.min(1, Number.isFinite(score) ? score : 0));
  return <div className="score-gauge" role="meter" aria-label="Verification score" aria-valuemin={0} aria-valuemax={1} aria-valuenow={value}><strong>{value.toFixed(2)}</strong><div><span style={{ width: `${value * 100}%` }} /></div></div>;
}

export function DecisionBadge({ decision }: { decision: string }) {
  const tone = decision === 'AUTO_ACCEPTED' || decision === 'READY' ? 'status-ok' : ['AUTO_REJECTED', 'BLOCKED', 'PRIORITY'].includes(decision) ? 'status-danger' : 'status-warn';
  return <span className={`status-badge ${tone}`}>{decision.replaceAll('_', ' ')}</span>;
}

export function HandoverResultCard({ result }: { result: { decision: string; conditions?: string[]; blockers?: string[]; reportId?: number } }) {
  return <article className="interservice-result"><header><DecisionBadge decision={result.decision} />{result.reportId && <small>Report #{result.reportId}</small>}</header>{!!result.blockers?.length && <div className="result-blockers"><strong>Blockers</strong><ul>{result.blockers.map((x, i) => <li key={i}>{x}</li>)}</ul></div>}{!!result.conditions?.length && <div className="result-conditions"><strong>Conditions</strong><ul>{result.conditions.map((x, i) => <li key={i}>{x}</li>)}</ul></div>}</article>;
}

export function ResultCard({ title, children, raw }: { title: string; children: ReactNode; raw?: unknown }) {
  return <article className="interservice-result"><h3>{title}</h3>{children}{raw !== undefined && <details><summary>Raw JSON</summary><pre>{JSON.stringify(raw, null, 2)}</pre></details>}</article>;
}

export function HowItWorks({ children }: { children: ReactNode }) {
  return <details className="feature-help"><summary>How it works</summary><p>{children}</p></details>;
}

export function MedicalState({ state }: { state: string }) {
  const explanations: Record<string, string> = {
    PRIORITY: 'Urgent VetCare condition found', NO_RECORD: 'No VetCare record',
    NO_CONDITION: 'No chronic condition found', NOT_IDENTIFIED: 'No Pawradise animal ID',
    VETCARE_UNAVAILABLE: 'VetCare is unavailable',
  };
  return <span className={`status-badge ${state === 'PRIORITY' ? 'status-danger' : 'status-warn'}`} title={explanations[state]}>{state.replaceAll('_', ' ')} · {explanations[state] || state}</span>;
}

