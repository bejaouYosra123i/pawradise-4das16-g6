import { del, get, post, put, request } from './http';

// Gateway prefix /vetcare + controller prefix /api/vetcare
const base = '/vetcare/api/vetcare';

export type AppointmentStatus = 'SCHEDULED' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';
export type Appointment = { veterinarian?: any; id: number; dateTime: string; reason?: string; status: AppointmentStatus; animalId: number; ownerId?: number; rescueMissionId?: number };
export type MedicalRecord = { id: number; animalId: number; bloodType?: string; allergies?: string; chronicConditions?: string; lastUpdated?: string };
export type VaccinationStatus = { upToDate: boolean; overdueVaccines: string[]; vaccinations: { id: number; vaccineName: string; administeredAt: string; nextDueDate?: string }[] };
export type Estimate = { totalCost: number; availableFunds: number; feasible: boolean; shortfall: number; lines: { requested: string; quantity: number; productName?: string; lineTotal?: number; available: boolean }[] };
export type Clearance = { animalId: number; cleared: boolean; blockers: string[]; warnings: string[] };

const patch = <T,>(path: string, body?: unknown) => request<T>(path, { method: 'PATCH', body: body ? JSON.stringify(body) : undefined });

export const vetcareApi = {
  list: (path: string) => get<any[]>(`/vetcare/api/vetcare/${path}`),
  add: (path: string, body: unknown) => post(`/vetcare/api/vetcare/${path}`, body),
  remove: (path: string, id: number) => del(`/vetcare/api/vetcare/${path}/${id}`),
  assign: (id: number, vetId: number) => put(`/vetcare/api/vetcare/appointments/${id}/veterinarian/${vetId}`, {}),
  consult: (id: number, body: unknown) => post(`/vetcare/api/vetcare/appointments/${id}/consultation`, body),
  consultations: (animalId: number) => get<any[]>(`/vetcare/api/vetcare/animals/${animalId}/consultations`),
  appointments: () => get<Appointment[]>(`${base}/appointments`),
  bookFromRequest: (body: unknown) => post<Appointment>(`${base}/appointments/from-rescue-request`, body),
  careFromMission: (missionId: number) => post<Appointment>(`${base}/appointments/from-rescue-mission/${missionId}`, {}),
  reschedule: (id: number, dateTime: string) => patch<Appointment>(`${base}/appointments/${id}/reschedule`, { dateTime }),
  setStatus: (id: number, action: 'cancel' | 'complete') => patch<Appointment>(`${base}/appointments/${id}/${action}`),
  records: () => get<MedicalRecord[]>(`${base}/medical-records`),
  createRecord: (body: unknown) => post<MedicalRecord>(`${base}/medical-records`, body),
  updateRecord: (id: number, body: unknown) => put<MedicalRecord>(`${base}/medical-records/${id}`, body),
  deleteRecord: (id: number) => del<void>(`${base}/medical-records/${id}`),
  vaccinationStatus: (animalId: number) => get<VaccinationStatus>(`${base}/animals/${animalId}/vaccination-status`),
  addVaccination: (body: unknown) => post<unknown>(`${base}/vaccinations`, body),
  estimate: (body: unknown) => post<Estimate>(`${base}/treatment-estimates`, body),
  clearance: (annonceId: number) => get<Clearance>(`${base}/adoption-clearance/${annonceId}`),
  runReminders: () => post<{ remindersPublished: number }>(`${base}/vaccine-reminders/run`, {}),
};
