import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LostFoundApiService } from '../services/lost-found-api.service';
import { VetcareApiService } from '../services/vetcare-api.service';
import { DecisionBadgeComponent } from '../../../shared/ui/decision-badge.component';
import { JsonViewerComponent } from '../../../shared/ui/json-viewer.component';
import { StepListComponent, StepItem } from '../../../shared/ui/step-list.component';
import { randomAnimalId, today } from '../../../core/api.config';
import { mapError, AppError } from '../../../core/http-error';
import { LostReport, UrgentLostReport } from '../models';

@Component({
  selector: 'app-s1',
  imports: [FormsModule, DecisionBadgeComponent, JsonViewerComponent, StepListComponent],
  templateUrl: './s1.component.html',
  styleUrl: './s1.component.scss',
})
export class S1Component {
  private lf = inject(LostFoundApiService);
  private vc = inject(VetcareApiService);

  animalId = signal(randomAnimalId());
  bloodType = signal('A+');
  allergies = signal('chicken');
  chronicConditions = signal('diabetes');

  petName = signal('Rex');
  animalType = signal('Dog');
  breed = signal('German Shepherd');
  color = signal('Brown');
  size = signal('Large');
  lostDate = signal(today());
  city = signal('Tunis');
  latitude = signal(36.8065);
  longitude = signal(10.1815);

  setupSteps = signal<StepItem[]>([]);
  report = signal<LostReport | null>(null);
  urgentList = signal<UrgentLostReport[]>([]);
  error = signal<AppError | null>(null);
  loading = signal(false);

  runSetup() {
    this.setupSteps.set([{ label: 'Create VetCare medical record', status: 'running' }]);
    this.vc.createMedicalRecord({
      animalId: this.animalId(),
      bloodType: this.bloodType(),
      allergies: this.allergies(),
      chronicConditions: this.chronicConditions(),
    }).subscribe({
      next: () => this.setupSteps.set([{ label: 'Create VetCare medical record', status: 'done' }]),
      error: (e) => this.setupSteps.set([{ label: 'Create VetCare medical record', status: 'error', detail: mapError(e).message }]),
    });
  }

  createReport() {
    this.error.set(null);
    this.loading.set(true);
    this.lf.createLostReport({
      reporterId: 'u1',
      petName: this.petName(),
      animalType: this.animalType(),
      breed: this.breed(),
      color: this.color(),
      size: this.size(),
      lostDate: this.lostDate(),
      city: this.city(),
      latitude: this.latitude(),
      longitude: this.longitude(),
      animalId: this.animalId() || null,
    }).subscribe({
      next: (r) => { this.report.set(r); this.loading.set(false); },
      error: (e) => { this.error.set(mapError(e)); this.loading.set(false); },
    });
  }

  rerunMedical() {
    const id = this.report()?.id;
    if (!id) return;
    this.loading.set(true);
    this.error.set(null);
    this.lf.rerunMedicalCheck(id).subscribe({
      next: (r) => { this.report.set(r); this.loading.set(false); },
      error: (e) => { this.error.set(mapError(e)); this.loading.set(false); },
    });
  }

  loadUrgent() {
    this.lf.getUrgentList().subscribe({
      next: (list) => this.urgentList.set(list),
      error: (e) => this.error.set(mapError(e)),
    });
  }

  newAnimalId() {
    this.animalId.set(randomAnimalId());
  }

  clearAnimalId() {
    this.animalId.set(0);
  }
}
