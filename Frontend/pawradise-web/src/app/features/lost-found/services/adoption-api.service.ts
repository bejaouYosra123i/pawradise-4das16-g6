import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';

@Injectable({ providedIn: 'root' })
export class AdoptionApiService {
  private http = inject(HttpClient);

  createAnnonce(body: any) {
    return this.http.post<any>(`${API.adoption}/annonces`, body);
  }

  getAnnonce(id: number) {
    return this.http.get<any>(`${API.adoption}/annonces/${id}`);
  }

  createCandidature(annonceId: number, body: any) {
    return this.http.post<any>(`${API.adoption}/annonces/${annonceId}/candidatures`, body);
  }

  updateCandidatureStatut(candidatureId: number, statut: string) {
    return this.http.patch<any>(`${API.adoption}/candidatures/${candidatureId}/statut?statut=${statut}`, {});
  }
}
