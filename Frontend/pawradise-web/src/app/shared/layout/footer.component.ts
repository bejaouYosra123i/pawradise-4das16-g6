import { Component } from '@angular/core';

@Component({
  selector: 'app-footer',
  template: `<footer class="site-footer"><div class="container">Pawradise 4DAS16-G6</div></footer>`,
  styles: [`
    .site-footer {
      text-align: center; padding: 20px 0; margin-top: 40px;
      font-size: 13px; color: var(--muted); border-top: 1px solid var(--section-bg);
    }
  `],
})
export class FooterComponent {}
