import { Component } from '@angular/core';

@Component({
  selector: 'app-a1',
  template: `
    <h2>A1. Injured Animal &rarr; Animal Rescue (RabbitMQ)</h2>
    <p class="scenario-desc">An injured found animal triggers a rescue request published via RabbitMQ.</p>
    <div class="card"><p style="color:var(--muted)">Coming soon — step 4 of the build plan.</p></div>
  `,
  styles: [`.scenario-desc { color: var(--muted); margin: 4px 0 12px; }`],
})
export class A1Component {}
