import { useAuth } from '../auth/AuthProvider';
import { en } from '../i18n/en';

export function useCurrentUser() {
  const { authenticated, userId, hasRole } = useAuth();
  return { userId: authenticated ? userId ?? '' : '', staff: authenticated && hasRole('ADMIN') };
}

export const t = en;
