import { DecisionBadge, HandoverResultCard, ResultCard, ScoreGauge } from './InterserviceUI';

function record(value: unknown): Record<string, unknown> | null {
  return value !== null && typeof value === 'object' && !Array.isArray(value) ? value as Record<string, unknown> : null;
}

export function LabResult({ value }: { value: unknown }) {
  if (Array.isArray(value) && value.length > 0 && record(value[0])?.report) {
    return <article className="interservice-result"><h3>Urgent lost reports</h3><div className="table-scroll"><table className="lab-table"><thead><tr><th>Pet</th><th>City</th><th>Medical alert</th><th>Time left</th></tr></thead><tbody>{value.map((entry, i) => {
      const item = record(entry) || {}, report = record(item.report) || {};
      return <tr key={i}><td>{String(report.petName || 'Unnamed')}</td><td>{String(report.city || '')}</td><td>{String(report.medicalAlert || '')}</td><td className={item.overdue ? 'result-blockers' : ''}>{item.overdue ? 'Overdue' : `${String(item.hoursLeft)}h`}</td></tr>;
    })}</tbody></table></div><details><summary>Raw JSON</summary><pre>{JSON.stringify(value, null, 2)}</pre></details></article>;
  }
  const row = record(value);
  if (Array.isArray(value)) return <div className="lab-result">{value.map((item, i) => <LabResult key={i} value={item} />)}</div>;
  if (!row) return <ResultCard title="Scenario result" raw={value}><p>{String(value ?? 'No result')}</p></ResultCard>;
  if (typeof row.decision === 'string' && Array.isArray(row.blockers)) return <ResultCard title="Handover result" raw={value}><HandoverResultCard result={row as { decision: string; blockers: string[]; conditions: string[] }} /></ResultCard>;
  const payload = record(row.message);
  const report = record(row.report);
  const item = payload || report || row;
  const fields = ['id', 'idAnimal', 'idRefuge', 'medicalCheck', 'medicalPriority', 'criticalWindowHours', 'medicalDeadline', 'medicalAlert', 'adoptionListingId', 'daysWaited', 'description', 'status', 'closureReason', 'closureNote', 'urgencyLevel', 'urgencyScore', 'locationAddress', 'sightingsCount', 'centroidLatitude', 'centroidLongitude', 'radiusKm'];
  const lists = ['details', 'urgencyReasons'];
  return <ResultCard title="Scenario result" raw={value}>
    {typeof item.decision === 'string' && <DecisionBadge decision={item.decision} />}
    {typeof item.score === 'number' && <ScoreGauge score={item.score} />}
    {typeof item.medicalCheck === 'string' && <DecisionBadge decision={item.medicalCheck} />}
    {typeof item.urgencyLevel === 'string' && <DecisionBadge decision={item.urgencyLevel} />}
    <dl className="lab-facts">{fields.filter(key => item[key] !== undefined && item[key] !== null).map(key => <div key={key}><dt>{key.replace(/([A-Z])/g, ' $1')}</dt><dd>{String(item[key])}</dd></div>)}</dl>
    {lists.filter(key => Array.isArray(item[key])).map(key => <div key={key}><strong>{key === 'details' ? 'Scoring breakdown' : 'Urgency reasons'}</strong><ul>{(item[key] as unknown[]).map((entry, i) => <li key={i}>{String(entry)}</li>)}</ul></div>)}
  </ResultCard>;
}
