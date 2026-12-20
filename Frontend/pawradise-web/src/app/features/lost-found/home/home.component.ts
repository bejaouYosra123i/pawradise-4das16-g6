import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HealthService, ServiceHealth } from '../services/health.service';
import { forkJoin } from 'rxjs';

interface ScenarioCard {
  code: string;
  title: string;
  story: string;
  chips: { label: string; cls: string }[];
  path: string;
}

@Component({
  selector: 'app-home',
  imports: [RouterLink],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss',
})
export class HomeComponent implements OnInit {
  private healthService = inject(HealthService);
  services = signal<ServiceHealth[]>([]);

  scenarios: ScenarioCard[] = [
    {
      code: 'S1', title: 'Medical Priority',
      story: 'A lost pet is checked against VetCare to flag urgent medical needs.',
      chips: [{ label: 'VetCare', cls: 'chip-vetcare' }],
      path: 's1-medical-priority',
    },
    {
      code: 'S2', title: 'Adoption Transfer',
      story: 'An unclaimed found animal is transferred to the Adoption service.',
      chips: [{ label: 'Adoption', cls: 'chip-adoption' }],
      path: 's2-adoption-transfer',
    },
    {
      code: 'M1', title: 'Claim Verification',
      story: 'An ownership claim is scored by cross-checking Adoption and VetCare data.',
      chips: [{ label: 'Adoption', cls: 'chip-adoption' }, { label: 'VetCare', cls: 'chip-vetcare' }],
      path: 'm1-claim-verification',
    },
    {
      code: 'M2', title: 'Safe Handover',
      story: 'Before returning an animal, rescue status and vaccinations are checked.',
      chips: [{ label: 'Animal Rescue', cls: 'chip-rescue' }, { label: 'VetCare', cls: 'chip-vetcare' }],
      path: 'm2-handover',
    },
    {
      code: 'A1', title: 'Injured Alert',
      story: 'An injured found animal triggers a rescue request via RabbitMQ.',
      chips: [{ label: 'Animal Rescue', cls: 'chip-rescue' }, { label: 'RabbitMQ', cls: 'chip-rabbitmq' }],
      path: 'a1-injured-alert',
    },
    {
      code: 'A2', title: 'Adoption Completed',
      story: 'When Adoption approves a candidature, Lost & Found closes the case via RabbitMQ.',
      chips: [{ label: 'Adoption', cls: 'chip-adoption' }, { label: 'RabbitMQ', cls: 'chip-rabbitmq' }],
      path: 'a2-adoption-completed',
    },
    {
      code: 'A3', title: 'Hot Zone Alert',
      story: 'Multiple sightings in a cluster trigger a rescue alert via RabbitMQ.',
      chips: [{ label: 'Animal Rescue', cls: 'chip-rescue' }, { label: 'RabbitMQ', cls: 'chip-rabbitmq' }],
      path: 'a3-hotzone',
    },
  ];

  ngOnInit() {
    forkJoin(this.healthService.checkAll()).subscribe(results => this.services.set(results));
  }
}
