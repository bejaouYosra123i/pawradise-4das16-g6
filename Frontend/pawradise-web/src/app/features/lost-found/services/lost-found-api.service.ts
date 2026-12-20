import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API } from '../../../core/api.config';
import { LostReport, FoundReport, OwnershipClaim, ClaimVerificationResult, HandoverResult, AdoptionTransferResult, UrgentLostReport, Sighting } from '../models';

@Injectable({ providedIn: 'root' })
export class LostFoundApiService {
  private http = inject(HttpClient);

  createLostReport(body: any) {
    return this.http.post<LostReport>(`${API.lostFound}/lost-reports`, body);
  }

  rerunMedicalCheck(id: number) {
    return this.http.post<LostReport>(`${API.lostFound}/lost-reports/${id}/medical-check`, {});
  }

  getUrgentList() {
    return this.http.get<UrgentLostReport[]>(`${API.lostFound}/lost-reports/urgent`);
  }

  createFoundReport(body: any) {
    return this.http.post<FoundReport>(`${API.lostFound}/found-reports`, body);
  }

  transferToAdoption(id: number) {
    return this.http.post<AdoptionTransferResult>(`${API.lostFound}/found-reports/${id}/transfer-to-adoption`, {});
  }

  requestRescue(id: number) {
    return this.http.post<any>(`${API.lostFound}/found-reports/${id}/rescue`, {});
  }

  submitClaim(reportId: number, body: any) {
    return this.http.post<OwnershipClaim>(`${API.lostFound}/reports/${reportId}/claims`, body);
  }

  verifyClaim(claimId: number) {
    return this.http.post<ClaimVerificationResult>(`${API.lostFound}/claims/${claimId}/verify`, {});
  }

  acceptClaim(claimId: number) {
    return this.http.put<OwnershipClaim>(`${API.lostFound}/claims/${claimId}/accept`, {});
  }

  handover(reportId: number) {
    return this.http.put<HandoverResult>(`${API.lostFound}/reports/${reportId}/handover`, {});
  }

  getReport(reportId: number) {
    return this.http.get<any>(`${API.lostFound}/reports/${reportId}`);
  }

  updateStatus(reportId: number, status: string) {
    return this.http.put<any>(`${API.lostFound}/reports/${reportId}/status`, { status });
  }

  addSighting(reportId: number, body: any) {
    return this.http.post<Sighting>(`${API.lostFound}/reports/${reportId}/sightings`, body);
  }
}
