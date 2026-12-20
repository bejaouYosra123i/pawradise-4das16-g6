import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { PawLogoComponent } from '../ui/paw-logo.component';

@Component({
  selector: 'app-header',
  imports: [RouterLink, RouterLinkActive, PawLogoComponent],
  template: `
    <header class="site-header">
      <div class="container header-inner">
        <a routerLink="/lost-found" class="brand">
          <app-paw-logo />
          <span class="brand-name">Pawradise</span>
        </a>
        <nav class="nav-links">
          <a routerLink="/lost-found" routerLinkActive="active" [routerLinkActiveOptions]="{exact:true}">Home</a>
          @for (s of scenarios; track s.code) {
            <a [routerLink]="'/lost-found/' + s.path" routerLinkActive="active">{{ s.code }}</a>
          }
        </nav>
      </div>
    </header>
  `,
  styles: [`
    .site-header { background: #fff; box-shadow: 0 1px 6px rgba(59,51,45,.06); position: sticky; top: 0; z-index: 100; }
    .header-inner { display: flex; align-items: center; justify-content: space-between; padding: 10px 24px; }
    .brand { display: flex; align-items: center; gap: 8px; text-decoration: none; }
    .brand-name { font-family: 'Baloo 2', cursive; font-size: 22px; font-weight: 800; color: var(--brown); }
    .nav-links { display: flex; gap: 6px; flex-wrap: wrap; }
    .nav-links a {
      padding: 5px 12px; border-radius: 999px; font-size: 13px; font-weight: 700;
      color: var(--muted); text-decoration: none; transition: all .15s;
    }
    .nav-links a:hover { color: var(--brown); background: var(--section-bg); }
    .nav-links a.active { color: var(--orange); background: var(--orange-light); }
  `],
})
export class HeaderComponent {
  scenarios = [
    { code: 'S1', path: 's1-medical-priority' },
    { code: 'S2', path: 's2-adoption-transfer' },
    { code: 'M1', path: 'm1-claim-verification' },
    { code: 'M2', path: 'm2-handover' },
    { code: 'A1', path: 'a1-injured-alert' },
    { code: 'A2', path: 'a2-adoption-completed' },
    { code: 'A3', path: 'a3-hotzone' },
  ];
}
