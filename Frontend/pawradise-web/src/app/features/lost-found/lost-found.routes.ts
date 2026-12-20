import { Routes } from '@angular/router';

export const LOST_FOUND_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./home/home.component').then(m => m.HomeComponent) },
  { path: 's1-medical-priority', loadComponent: () => import('./s1-medical-priority/s1.component').then(m => m.S1Component) },
  { path: 's2-adoption-transfer', loadComponent: () => import('./s2-adoption-transfer/s2.component').then(m => m.S2Component) },
  { path: 'm1-claim-verification', loadComponent: () => import('./m1-claim-verification/m1.component').then(m => m.M1Component) },
  { path: 'm2-handover', loadComponent: () => import('./m2-handover/m2.component').then(m => m.M2Component) },
  { path: 'a1-injured-alert', loadComponent: () => import('./a1-injured-alert/a1.component').then(m => m.A1Component) },
  { path: 'a2-adoption-completed', loadComponent: () => import('./a2-adoption-completed/a2.component').then(m => m.A2Component) },
  { path: 'a3-hotzone', loadComponent: () => import('./a3-hotzone/a3.component').then(m => m.A3Component) },
];
