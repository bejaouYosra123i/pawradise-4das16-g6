import { Component } from '@angular/core';

@Component({
  selector: 'app-top-bar',
  template: `<div class="top-bar"><span>Lost &amp; Found &middot; Pawradise</span></div>`,
  styles: [`
    .top-bar {
      background: #fff; text-align: center; padding: 6px 0;
      font-family: 'Baloo 2', cursive; font-size: 13px; font-weight: 700;
      color: var(--orange); letter-spacing: .5px;
      border-bottom: 1px solid var(--section-bg);
    }
  `],
})
export class TopBarComponent {}
