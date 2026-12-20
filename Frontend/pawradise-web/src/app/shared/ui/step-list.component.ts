import { Component, input } from '@angular/core';

export interface StepItem {
  label: string;
  status: 'pending' | 'running' | 'done' | 'error';
  detail?: string;
}

@Component({
  selector: 'app-step-list',
  template: `
    <ul class="step-list">
      @for (step of steps(); track step.label) {
        <li [class]="'step-' + step.status">
          <span class="step-icon">
            @switch (step.status) {
              @case ('done') { &#10003; }
              @case ('error') { &#10007; }
              @case ('running') { &#8987; }
              @default { &#9679; }
            }
          </span>
          <span>{{ step.label }}</span>
          @if (step.detail) {
            <span class="step-detail">{{ step.detail }}</span>
          }
        </li>
      }
    </ul>
  `,
  styles: [`
    .step-list { list-style: none; padding: 0; }
    .step-list li { display: flex; align-items: center; gap: 8px; padding: 4px 0; font-size: 14px; }
    .step-icon { width: 18px; text-align: center; font-weight: 700; }
    .step-done .step-icon { color: var(--green); }
    .step-error .step-icon { color: var(--red); }
    .step-running .step-icon { color: var(--orange); }
    .step-detail { font-size: 12px; color: var(--muted); }
  `],
})
export class StepListComponent {
  steps = input.required<StepItem[]>();
}
