import { useState } from 'react';
import { useAuth } from '../../auth/AuthProvider';
import { Modal } from '../../components/ui';

export function useSignInPrompt() {
  const auth = useAuth();
  const [open, setOpen] = useState(false);
  const requireSignIn = (action: () => void) => {
    if (auth.authenticated) action();
    else setOpen(true);
  };
  const prompt = open && <Modal title="Sign in required" onClose={() => setOpen(false)}>
    <p>Sign in to perform this action.</p>
    <button type="button" className="btn primary" onClick={() => auth.login()}>Sign in</button>
  </Modal>;
  return { requireSignIn, prompt };
}
