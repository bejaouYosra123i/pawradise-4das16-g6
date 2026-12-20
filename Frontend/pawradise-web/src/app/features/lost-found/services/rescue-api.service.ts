import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';

@Injectable({ providedIn: 'root' })
export class RescueApiService {
  private http = inject(HttpClient);

  createRequest(body: any) {
    return this.http.post<any>(`${API.rescue}/requests`, body);
  }

  createMission(body: any) {
    return this.http.post<any>(`${API.rescue}/missions`, body);
  }
}
