import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';

@Injectable({ providedIn: 'root' })
export class VetcareApiService {
  private http = inject(HttpClient);

  createMedicalRecord(body: { animalId: number; bloodType: string; allergies: string; chronicConditions: string }) {
    return this.http.post<any>(`${API.vetcare}/medical-records`, body);
  }

  createVaccination(body: any) {
    return this.http.post<any>(`${API.vetcare}/vaccinations`, body);
  }
}
