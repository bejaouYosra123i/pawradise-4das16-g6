import { del, get, post, put, request } from './http';

export type Annonce = {
    id: number;
    idAnimal: string;
    idRefuge: string;
    description: string | null;
    dateAnnonce: string | null;
    disponible: boolean;
};

export type AnnonceDetails = Annonce & {
    nombreCandidatures: number;
    rapportLostAndFound: unknown | null;
    origine: string;
    statutMission: string;
};

export type StatutCandidature =
    | 'EN_ATTENTE'
    | 'EN_EXAMEN'
    | 'APPROUVEE'
    | 'REFUSEE'
    | 'ANNULEE';

export type Candidature = {
    id: number;
    idCandidat: string;
    message: string | null;
    dateDepot: string | null;
    statut: StatutCandidature;
};

export type AnnonceInput = Pick<
    Annonce,
    'idAnimal' | 'idRefuge' | 'description' | 'disponible'
>;

export type CandidatureInput = {
    idCandidat: string;
    message: string;
};

export const adoptionApi = {
    list: (disponible?: boolean) =>
        get<Annonce[]>(
            `/adoption/api/annonces${disponible === undefined ? '' : `?disponible=${disponible}`}`
        ),
    details: (id: number) =>
        get<AnnonceDetails>(`/adoption/api/annonces/${id}/details`),
    create: (data: AnnonceInput) => post<Annonce>('/adoption/api/annonces', data),
    update: (id: number, data: AnnonceInput) =>
        put<Annonce>(`/adoption/api/annonces/${id}`, data),
    remove: (id: number) => del<void>(`/adoption/api/annonces/${id}`),
    publish: (id: number) =>
        request<Annonce>(`/adoption/api/annonces/${id}/publier`, {
            method: 'PATCH',
        }),
    close: (id: number) =>
        request<Annonce>(`/adoption/api/annonces/${id}/cloturer`, {
            method: 'PATCH',
        }),
    candidates: (id: number) =>
        get<Candidature[]>(`/adoption/api/annonces/${id}/candidatures`),
    allCandidates: () => get<Candidature[]>('/adoption/api/candidatures'),
    createCandidate: (id: number, data: CandidatureInput) =>
        post<Candidature>(`/adoption/api/annonces/${id}/candidatures`, data),
    updateCandidate: (id: number, data: CandidatureInput) =>
        put<Candidature>(`/adoption/api/candidatures/${id}`, data),
    changeCandidateStatus: (id: number, status: StatutCandidature) =>
        request<Candidature>(`/adoption/api/candidatures/${id}/statut?statut=${status}`, {
            method: 'PATCH',
        }),
    removeCandidate: (id: number) => del<void>(`/adoption/api/candidatures/${id}`),
    clearance: (id: number) =>
        get<unknown>(`/vetcare/api/vetcare/adoption-clearance/${id}`),
};