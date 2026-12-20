import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';
import { catchError, map, of } from 'rxjs';

export interface ServiceHealth {
  name: string;
  up: boolean;
}

@Injectable({ providedIn: 'root' })
export class HealthService {
  private http = inject(HttpClient);

  checkAll() {
    const services: { name: string; url: string }[] = [
      { name: 'Lost & Found', url: API.health.lostFound },
      { name: 'VetCare', url: API.health.vetcare },
      { name: 'Adoption', url: API.health.adoption },
      { name: 'Animal Rescue', url: API.health.rescue },
    ];
    return services.map(s =>
      this.http.get<any>(s.url).pipe(
        map(() => ({ name: s.name, up: true })),
        catchError(() => of({ name: s.name, up: false })),
      )
    );
  }
}
