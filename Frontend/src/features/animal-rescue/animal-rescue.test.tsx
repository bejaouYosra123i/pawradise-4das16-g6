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

  it('highlights high-risk cases with red alert badges and animal photos interactively', async () => {
    authMock.authenticated = true;
    authMock.roles = ['RESCUE_SERVICE'];
    vi.mocked(animalRescueApi.listRequests).mockResolvedValue([
      {
        id: 10,
        animalId: null,
        animalType: 'cat',
        reporterName: 'Karim',
        reporterPhone: '55332211',
        description: 'Kitten trapped under vehicle',
        photoUrl: '/assets/rescue/cat-rescue.jpg',
        locationAddress: 'Tunis Centre',
        urgencyLevel: 'CRITICAL',
        urgencyScore: 100,
        status: 'PENDING',
        reportedAt: '2026-12-29T18:00:00',
        sourceReportId: null,
        triageNotes: null,
      },
      {
        id: 11,
        animalId: null,
        animalType: 'dog',
        reporterName: 'Salma',
        reporterPhone: null,
        description: 'Calm puppy near park',
        photoUrl: null,
        locationAddress: 'Lac 2',
        urgencyLevel: 'LOW',
        urgencyScore: 10,
        status: 'PENDING',
        reportedAt: '2026-12-29T18:05:00',
        sourceReportId: null,
        triageNotes: null,
      },
    ]);

    renderPage();

    await waitFor(() => expect(screen.getByText(/1 active high-risk or alert signal detected/i)).toBeInTheDocument());
    expect(screen.getByText('CRITICAL RISK · 100/100')).toBeInTheDocument();
    expect(screen.getByAltText('cat at Tunis Centre')).toHaveAttribute('src', '/assets/rescue/cat-rescue.jpg');
    expect(screen.queryByText(/Request #\d+/)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Focus High & Critical/i }));
    expect(screen.getByText('Tunis Centre')).toBeInTheDocument();
    expect(screen.queryByText('Lac 2')).not.toBeInTheDocument();
  });

  it('opens separate sub-pages for create/edit and confirms deletion in modal', async () => {
    authMock.authenticated = true;
    authMock.roles = ['RESCUE_SERVICE'];
    vi.mocked(animalRescueApi.listRequests).mockResolvedValue([
      {
        id: 25,
        animalId: null,
        animalType: 'dog',
        reporterName: 'Nadia',
        reporterPhone: '20111222',
        description: 'Stray dog near school',
        photoUrl: '/assets/rescue/dog-rescue.jpg',
        locationAddress: 'Ariana',
        urgencyLevel: 'HIGH',
        urgencyScore: 70,
        status: 'PENDING',
        reportedAt: '2026-12-29T18:00:00',
        sourceReportId: null,
        triageNotes: null,
      },
    ]);
    vi.mocked(animalRescueApi.deleteRequest).mockResolvedValue(undefined);

    renderPage();

    await waitFor(() => expect(screen.getByText('Ariana')).toBeInTheDocument());

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    expect(screen.getByRole('heading', { name: /Edit Dog request/i })).toBeInTheDocument();
    expect(screen.queryByText('Stray dog near school')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Back to Requests/i }));
    expect(screen.getByRole('heading', { name: 'Rescue requests' })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Delete' }));
    expect(screen.getByRole('dialog', { name: /Delete Dog request\?/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm delete' }));

    await waitFor(() => expect(animalRescueApi.deleteRequest).toHaveBeenCalledWith(25));
  });
});
