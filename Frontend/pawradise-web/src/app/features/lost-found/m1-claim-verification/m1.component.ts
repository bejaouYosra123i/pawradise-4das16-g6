import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LostFoundApiService } from '../services/lost-found-api.service';
import { VetcareApiService } from '../services/vetcare-api.service';
import { AdoptionApiService } from '../services/adoption-api.service';
import { DecisionBadgeComponent } from '../../../shared/ui/decision-badge.component';
import { JsonViewerComponent } from '../../../shared/ui/json-viewer.component';
import { StepListComponent, StepItem } from '../../../shared/ui/step-list.component';
import { randomAnimalId, today } from '../../../core/api.config';
import { mapError, AppError } from '../../../core/http-error';
import { ClaimVerificationResult, FoundReport } from '../models';

interface ClaimCard {
  label: string;
  claimantId: string;
  declaredBloodType: string;
  declaredAllergies: string;
  declaredConditions: string;
  evidenceType: string;
  claimId: number | null;
  result: ClaimVerificationResult | null;
  loading: boolean;
  error: AppError | null;
}

@Component({
  selector: 'app-m1',
  imports: [FormsModule, DecisionBadgeComponent, JsonViewerComponent, StepListComponent],
  templateUrl: './m1.component.html',
  styleUrl: './m1.component.scss',
})
export class M1Component {
  private lf = inject(LostFoundApiService);
  private vc = inject(VetcareApiService);
  private ad = inject(AdoptionApiService);

  animalId = signal(randomAnimalId());
  setupSteps = signal<StepItem[]>([]);
  foundReportId = signal<number | null>(null);
  error = signal<AppError | null>(null);
  reportStatus = signal<any>(null);

  stranger: ClaimCard = {
    label: 'Stranger', claimantId: 'stranger9',
    declaredBloodType: 'A-', declaredAllergies: 'none', declaredConditions: 'none',
    evidenceType: 'PHOTO', claimId: null, result: null, loading: false, error: null,
  };

  owner: ClaimCard = {
    label: 'Real owner', claimantId: 'owner1',
    declaredBloodType: 'B+', declaredAllergies: 'pollen', declaredConditions: 'epilepsy',
    evidenceType: 'MICROCHIP', claimId: null, result: null, loading: false, error: null,
  };

  async runSetup() {
    const aid = this.animalId();
    const steps: StepItem[] = [
      { label: 'Create VetCare record (B+, pollen, epilepsy)', status: 'running' },
      { label: 'Create Adoption annonce', status: 'pending' },
      { label: 'Create candidature', status: 'pending' },
      { label: 'EN_EXAMEN', status: 'pending' },
      { label: 'APPROUVEE', status: 'pending' },
      { label: 'Create found report', status: 'pending' },
    ];
    this.setupSteps.set([...steps]);

    try {
      await this.vc.createMedicalRecord({ animalId: aid, bloodType: 'B+', allergies: 'pollen', chronicConditions: 'epilepsy' }).toPromise();
      steps[0].status = 'done'; steps[1].status = 'running'; this.setupSteps.set([...steps]);

      const annonce: any = await this.ad.createAnnonce({ idAnimal: String(aid), idRefuge: 'R1', description: 'Chien adopté il y a un an', disponible: true }).toPromise();
      const annonceId = annonce.id;
      steps[1] = { ...steps[1], status: 'done', detail: `Annonce #${annonceId}` };
      steps[2].status = 'running'; this.setupSteps.set([...steps]);

      const cand: any = await this.ad.createCandidature(annonceId, { idCandidat: 'owner1', message: 'Je souhaite adopter ce chien' }).toPromise();
      const candidatureId = cand.id;
      steps[2] = { ...steps[2], status: 'done', detail: `Candidature #${candidatureId}` };
      steps[3].status = 'running'; this.setupSteps.set([...steps]);

      await this.ad.updateCandidatureStatut(candidatureId, 'EN_EXAMEN').toPromise();
      steps[3].status = 'done'; steps[4].status = 'running'; this.setupSteps.set([...steps]);

      await this.ad.updateCandidatureStatut(candidatureId, 'APPROUVEE').toPromise();
      steps[4].status = 'done'; steps[5].status = 'running'; this.setupSteps.set([...steps]);

      const report: any = await this.lf.createFoundReport({
        reporterId: 'u3', foundDate: today(), injured: false,
        animalType: 'Dog', breed: 'Labrador', color: 'Black', size: 'Large',
        city: 'Tunis', latitude: 36.81, longitude: 10.18, animalId: aid,
      }).toPromise();
      this.foundReportId.set(report.id);
      steps[5] = { ...steps[5], status: 'done', detail: `Report #${report.id}` };
      this.setupSteps.set([...steps]);
    } catch (e: any) {
      const idx = steps.findIndex(s => s.status === 'running');
      if (idx >= 0) steps[idx] = { ...steps[idx], status: 'error', detail: mapError(e).message };
      this.setupSteps.set([...steps]);
    }
  }

  submitClaim(card: ClaimCard) {
    const rid = this.foundReportId();
    if (!rid) return;
    card.loading = true;
    card.error = null;
    this.lf.submitClaim(rid, {
      claimantId: card.claimantId,
      message: `I am the ${card.label.toLowerCase()}`,
      declaredBloodType: card.declaredBloodType,
      declaredAllergies: card.declaredAllergies,
      declaredConditions: card.declaredConditions,
      evidences: [{ type: card.evidenceType, fileUrl: 'https://example.com/proof.jpg' }],
    }).subscribe({
      next: (c) => { card.claimId = c.id; card.loading = false; },
      error: (e) => { card.error = mapError(e); card.loading = false; },
    });
  }

  verifyClaim(card: ClaimCard) {
    if (!card.claimId) return;
    card.loading = true;
    card.error = null;
    this.lf.verifyClaim(card.claimId).subscribe({
      next: (r) => { card.result = r; card.loading = false; },
      error: (e) => { card.error = mapError(e); card.loading = false; },
    });
  }

  checkReportStatus() {
    const rid = this.foundReportId();
    if (!rid) return;
    this.lf.getReport(rid).subscribe({
      next: (r) => this.reportStatus.set(r),
      error: (e) => this.error.set(mapError(e)),
    });
  }

  newAnimalId() { this.animalId.set(randomAnimalId()); }
}
