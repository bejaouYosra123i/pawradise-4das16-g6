import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import AnimalRescuePage from './AnimalRescuePage';
import { animalRescueApi } from '../../api/animal-rescue';

const authMock = vi.hoisted(() => ({
  roles: [] as string[],
  authenticated: false,
  login: vi.fn(),
}));

vi.mock('../../auth/AuthProvider', () => ({
  useAuth: () => ({
    ready: true,
    authenticated: authMock.authenticated,
    roles: authMock.roles,
    hasRole: (...roles: string[]) => roles.some((role) => authMock.roles.includes(role)),
    login: authMock.login,
  }),
}));

vi.mock('../../api/animal-rescue', () => ({
  animalRescueApi: {
    listRequests: vi.fn(),
    createRequest: vi.fn(),
    updateRequest: vi.fn(),
    deleteRequest: vi.fn(),
    listMissions: vi.fn(),
    createMission: vi.fn(),
    updateMission: vi.fn(),
    deleteMission: vi.fn(),
    assignTeam: vi.fn(),
    smartAssign: vi.fn(),
    dispatch: vi.fn(),
    requestResources: vi.fn(),
    procureResources: vi.fn(),
    syncResources: vi.fn(),
    startMission: vi.fn(),
    completeMission: vi.fn(),
    listTeams: vi.fn(),
    createTeam: vi.fn(),
    updateTeam: vi.fn(),
    deleteTeam: vi.fn(),
    listResources: vi.fn(),
    createResource: vi.fn(),
    updateResource: vi.fn(),
    deleteResource: vi.fn(),
  },
}));

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <AnimalRescuePage />
    </QueryClientProvider>,
  );
}

describe('AnimalRescuePage role access', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    authMock.roles = [];
    authMock.authenticated = false;
    vi.mocked(animalRescueApi.listRequests).mockResolvedValue([]);
    vi.mocked(animalRescueApi.listMissions).mockResolvedValue([]);
    vi.mocked(animalRescueApi.listTeams).mockResolvedValue([]);
    vi.mocked(animalRescueApi.listResources).mockResolvedValue([]);
    vi.mocked(animalRescueApi.createRequest).mockResolvedValue({} as never);
  });

  it('lets visitors see public missions but does not request protected rescue data', async () => {
    renderPage();

    await waitFor(() => expect(animalRescueApi.listMissions).toHaveBeenCalled());
    expect(animalRescueApi.listRequests).not.toHaveBeenCalled();
    expect(animalRescueApi.listTeams).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: 'Report an animal' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Report an animal' }));
    expect(screen.getByText((_, element) =>
      element?.tagName === 'P' && element.textContent?.includes('You need a Keycloak account with the USER role') === true,
    )).toBeInTheDocument();
  });

  it('allows USER reporters to submit a rescue request without exposing management lists', async () => {
    authMock.authenticated = true;
    authMock.roles = ['USER'];
    renderPage();
    fireEvent.click(screen.getByRole('button', { name: 'Report an animal' }));

    fireEvent.change(screen.getByLabelText('Animal type'), { target: { value: 'Dog' } });
    fireEvent.change(screen.getByLabelText('Your name'), { target: { value: 'Alex' } });
    fireEvent.change(screen.getByLabelText('Location'), { target: { value: '12 River Road' } });
    fireEvent.change(screen.getByLabelText('What happened?'), { target: { value: 'Injured animal by the road' } });
    fireEvent.click(screen.getByRole('button', { name: 'Send rescue request' }));

    await waitFor(() => expect(animalRescueApi.createRequest).toHaveBeenCalledWith({
      animalId: null,
      animalType: 'Dog',
      reporterName: 'Alex',
      reporterPhone: null,
      description: 'Injured animal by the road',
      photoUrl: null,
      locationAddress: '12 River Road',
      urgencyLevel: 'MEDIUM',
    }));
    expect(animalRescueApi.listRequests).not.toHaveBeenCalled();
    expect(animalRescueApi.listTeams).not.toHaveBeenCalled();
  });

  it('loads the management workspace only for rescue staff or administrators', async () => {
    authMock.authenticated = true;
    authMock.roles = ['RESCUE_SERVICE'];
    renderPage();

    await waitFor(() => expect(animalRescueApi.listRequests).toHaveBeenCalled());
    expect(animalRescueApi.listTeams).toHaveBeenCalled();
    expect(animalRescueApi.listResources).toHaveBeenCalled();
    expect(screen.getByRole('heading', { name: 'Rescue requests' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Teams/ })).toBeInTheDocument();
  });
});
