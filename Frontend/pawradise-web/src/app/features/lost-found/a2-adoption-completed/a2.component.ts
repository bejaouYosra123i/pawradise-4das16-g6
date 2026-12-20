import { Component } from '@angular/core';

@Component({
  selector: 'app-a2',
  template: `
    <h2>A2. Adoption Completed &rarr; Case Closed (RabbitMQ)</h2>
    <p class="scenario-desc">When Adoption approves a candidature, Lost &amp; Found closes the case automatically via RabbitMQ.</p>
    <div class="card"><p style="color:var(--muted)">Coming soon — step 4 of the build plan.</p></div>
  `,
  styles: [`.scenario-desc { color: var(--muted); margin: 4px 0 12px; }`],
})
export class A2Component {}
