import { getUsername, logout } from './keycloak';

export default function AuthControls() {
  return (
    <div className="auth-controls">
      <span>{getUsername()}</span>
      <button
        className="btn secondary auth-logout"
        type="button"
        onClick={() => void logout()}
      >
        Sign out
      </button>
    </div>
  );
}
