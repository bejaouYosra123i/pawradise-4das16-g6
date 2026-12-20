import { Component } from '@angular/core';

@Component({
  selector: 'app-s2',
  template: `
    <h2>S2. Unclaimed Animal &rarr; Adoption</h2>
    <p class="scenario-desc">An unclaimed found animal is transferred to the Adoption service after the waiting period.</p>
    <div class="card"><p style="color:var(--muted)">Coming soon — step 4 of the build plan.</p></div>
  `,
  styles: [`.scenario-desc { color: var(--muted); margin: 4px 0 12px; }`],
})
export class S2Component {}
