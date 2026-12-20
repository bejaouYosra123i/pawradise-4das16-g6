import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LostFoundApiService } from '../services/lost-found-api.service';
import { VetcareApiService } from '../services/vetcare-api.service';
import { RescueApiService } from '../services/rescue-api.service';
import { DecisionBadgeComponent } from '../../../shared/ui/decision-badge.component';
import { JsonViewerComponent } from '../../../shared/ui/json-viewer.component';
import { StepListComponent, StepItem } from '../../../shared/ui/step-list.component';
import { randomAnimalId, today } from '../../../core/api.config';
import { mapError, AppError } from '../../../core/http-error';
import { HandoverResult } from '../models';

@Component({
  selector: 'app-m2',
  imports: [FormsModule, DecisionBadgeComponent, JsonViewerComponent, StepListComponent],
  templateUrl: './m2.component.html',
  styleUrl: './m2.component.scss',
})
export class M2Component {
  private lf = inject(LostFoundApiService);
  private vc = inject(VetcareApiService);
  private rescue = inject(RescueApiService);

  animalIdA = signal(randomAnimalId());
  animalIdB = signal(randomAnimalId());

  setupStepsA = signal<StepItem[]>([]);
  setupStepsB = signal<StepItem[]>([]);
  reportIdA = signal<number | null>(null);
  reportIdB = signal<number | null>(null);

  resultA = signal<HandoverResult | null>(null);
  resultB = signal<HandoverResult | null>(null);
  errorA = signal<AppError | null>(null);
  errorB = signal<AppError | null>(null);
  loadingA = signal(false);
  loadingB = signal(false);

  statusError = signal<AppError | null>(null);

  async setupCaseA() {
    const aid = this.animalIdA();
    const steps: StepItem[] = [
      { label: 'Create VetCare record (O, none, none)', status: 'running' },
      { label: 'Create rescue request', status: 'pending' },
      { label: 'Create rescue mission', status: 'pending' },
      { label: 'Create found report', status: 'pending' },
      { label: 'Submit & accept claim', status: 'pending' },
    ];
    this.setupStepsA.set([...steps]);

    try {
      await this.vc.createMedicalRecord({ animalId: aid, bloodType: 'O', allergies: 'none', chronicConditions: 'none' }).toPromise();
      steps[0].status = 'done'; steps[1].status = 'running'; this.setupStepsA.set([...steps]);

      const req: any = await this.rescue.createRequest({
        animalId: aid, animalType: 'Chien', reporterName: 'Sarra', reporterPhone: '21299856',
        description: 'Chien blessé près du marché', locationAddress: 'Marché central, Tunis', urgencyLevel: 'HIGH',
      }).toPromise();
      steps[1] = { ...steps[1], status: 'done', detail: `Request #${req.id}` };
      steps[2].status = 'running'; this.setupStepsA.set([...steps]);

      const mission: any = await this.rescue.createMission({
        requestId: req.id, missionCode: 'MSN-' + Date.now(), animalCondition: 'Patte blessée',
      }).toPromise();
      steps[2] = { ...steps[2], status: 'done', detail: `Mission #${mission.id}` };
      steps[3].status = 'running'; this.setupStepsA.set([...steps]);

      const report: any = await this.lf.createFoundReport({
        reporterId: 'u4', foundDate: today(), injured: false,
        animalType: 'Dog', breed: 'Mixed', color: 'Brown', size: 'Medium',
        city: 'Tunis', latitude: 36.80, longitude: 10.18, animalId: aid,
      }).toPromise();
      this.reportIdA.set(report.id);
      steps[3] = { ...steps[3], status: 'done', detail: `Report #${report.id}` };
      steps[4].status = 'running'; this.setupStepsA.set([...steps]);

      const claim: any = await this.lf.submitClaim(report.id, {
        claimantId: 'ownerA', message: 'My dog',
        declaredBloodType: 'O', declaredAllergies: 'none', declaredConditions: 'none',
        evidences: [{ type: 'PHOTO', fileUrl: 'https://example.com/proof.jpg' }],
      }).toPromise();
      await this.lf.acceptClaim(claim.id).toPromise();
      steps[4] = { ...steps[4], status: 'done', detail: `Claim #${claim.id} accepted` };
      this.setupStepsA.set([...steps]);
    } catch (e: any) {
      const idx = steps.findIndex(s => s.status === 'running');
      if (idx >= 0) steps[idx] = { ...steps[idx], status: 'error', detail: mapError(e).message };
      this.setupStepsA.set([...steps]);
    }
  }

  async setupCaseB() {
    const aid = this.animalIdB();
    const steps: StepItem[] = [
      { label: 'Create VetCare record (A+, none, none)', status: 'running' },
      { label: 'Create overdue vaccination', status: 'pending' },
      { label: 'Create found report', status: 'pending' },
      { label: 'Submit & accept claim', status: 'pending' },
    ];
    this.setupStepsB.set([...steps]);

    try {
      await this.vc.createMedicalRecord({ animalId: aid, bloodType: 'A+', allergies: 'none', chronicConditions: 'none' }).toPromise();
      steps[0].status = 'done'; steps[1].status = 'running'; this.setupStepsB.set([...steps]);

      await this.vc.createVaccination({
        animalId: aid, vaccineName: 'Distemper', vaccineType: 'core', batchNumber: 'D-7',
        administeredAt: '2025-01-10', nextDueDate: '2026-01-10',
      }).toPromise();
      steps[1].status = 'done'; steps[2].status = 'running'; this.setupStepsB.set([...steps]);

      const report: any = await this.lf.createFoundReport({
        reporterId: 'u5', foundDate: today(), injured: false,
        animalType: 'Dog', breed: 'Poodle', color: 'White', size: 'Small',
        city: 'Tunis', latitude: 36.82, longitude: 10.17, animalId: aid,
      }).toPromise();
      this.reportIdB.set(report.id);
      steps[2] = { ...steps[2], status: 'done', detail: `Report #${report.id}` };
      steps[3].status = 'running'; this.setupStepsB.set([...steps]);

      const claim: any = await this.lf.submitClaim(report.id, {
        claimantId: 'ownerB', message: 'My dog',
        declaredBloodType: 'A+', declaredAllergies: 'none', declaredConditions: 'none',
        evidences: [{ type: 'PHOTO', fileUrl: 'https://example.com/proof.jpg' }],
      }).toPromise();
      await this.lf.acceptClaim(claim.id).toPromise();
      steps[3] = { ...steps[3], status: 'done', detail: `Claim #${claim.id} accepted` };
      this.setupStepsB.set([...steps]);
    } catch (e: any) {
      const idx = steps.findIndex(s => s.status === 'running');
      if (idx >= 0) steps[idx] = { ...steps[idx], status: 'error', detail: mapError(e).message };
      this.setupStepsB.set([...steps]);
    }
  }

  handover(caseId: 'A' | 'B') {
    const rid = caseId === 'A' ? this.reportIdA() : this.reportIdB();
    if (!rid) return;
    const setLoading = caseId === 'A' ? this.loadingA : this.loadingB;
    const setResult = caseId === 'A' ? this.resultA : this.resultB;
    const setError = caseId === 'A' ? this.errorA : this.errorB;
    setLoading.set(true);
    setError.set(null);
    setResult.set(null);
    this.lf.handover(rid).subscribe({
      next: (r) => { setResult.set(r); setLoading.set(false); },
      error: (e) => {
        const body = e.error;
        if (e.status === 409 && body?.decision) {
          setResult.set(body as HandoverResult);
        } else {
          setError.set(mapError(e));
        }
        setLoading.set(false);
      },
    });
  }

  tryRecovered(caseId: 'A' | 'B') {
    const rid = caseId === 'A' ? this.reportIdA() : this.reportIdB();
    if (!rid) return;
    this.statusError.set(null);
    this.lf.updateStatus(rid, 'RECOVERED').subscribe({
      error: (e) => this.statusError.set(mapError(e)),
    });
  }

  newIdA() { this.animalIdA.set(randomAnimalId()); }
  newIdB() { this.animalIdB.set(randomAnimalId()); }
}
