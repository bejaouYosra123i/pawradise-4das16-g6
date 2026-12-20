import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', redirectTo: 'lost-found', pathMatch: 'full' },
  {
    path: 'lost-found',
    loadChildren: () =>
      import('./features/lost-found/lost-found.routes').then(m => m.LOST_FOUND_ROUTES),
  },
];
