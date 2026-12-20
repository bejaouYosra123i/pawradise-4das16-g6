import { Component } from '@angular/core';

@Component({
  selector: 'app-a3',
  template: `
    <h2>A3. Hot Zone Alert (RabbitMQ)</h2>
    <p class="scenario-desc">Multiple sightings of a lost pet in a small area trigger a rescue alert via RabbitMQ.</p>
    <div class="card"><p style="color:var(--muted)">Coming soon — step 4 of the build plan.</p></div>
  `,
  styles: [`.scenario-desc { color: var(--muted); margin: 4px 0 12px; }`],
})
export class A3Component {}
