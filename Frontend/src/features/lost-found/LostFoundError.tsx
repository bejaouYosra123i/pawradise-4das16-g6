import { useAuth } from '../../auth/AuthProvider';
import { ApiError } from '../../api/http';
import { en } from '../../i18n/en';

export default function LostFoundError({ error, retry }: { error: unknown; retry: () => void }) {
  const auth = useAuth();
  const status = error instanceof ApiError ? error.status : 0;
  const message = status === 401 ? 'Sign in required.' : status === 403 ? 'Access denied.' :
    error instanceof Error ? error.message : en.common.serviceError;
  return <div className="error-panel" role="alert">
    <p>{message}</p>
    {status === 401 ? <button className="btn secondary" onClick={() => auth.login()}>Sign in</button> :
      status !== 403 && <button className="btn secondary" onClick={retry}>{en.common.retry}</button>}
  </div>;
}
