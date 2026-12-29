import '@testing-library/jest-dom/vitest';
import { vi } from 'vitest';

vi.mock('./auth/keycloak', () => ({
  initializeKeycloak: vi.fn().mockResolvedValue(true),
  getAccessToken: vi.fn().mockResolvedValue('test-access-token'),
  isAdmin: vi.fn().mockReturnValue(true),
  getUsername: vi.fn().mockReturnValue('Test user'),
  login: vi.fn().mockResolvedValue(undefined),
  logout: vi.fn().mockResolvedValue(undefined),
}));
