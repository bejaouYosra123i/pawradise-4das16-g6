import { Component, input, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';

@Component({
  selector: 'app-json-viewer',
  imports: [JsonPipe],
  template: `
    <div class="json-toggle">
      <button class="btn btn-sm btn-teal" (click)="open.set(!open())">
        {{ open() ? 'Hide' : 'Raw' }} JSON
      </button>
      @if (open()) {
        <pre class="json-pre">{{ data() | json }}</pre>
      }
    </div>
  `,
  styles: [`
    .json-toggle { margin-top: 12px; }
    .json-pre {
      margin-top: 8px; padding: 12px; background: var(--section-bg);
      border-radius: 10px; font-size: 12px; overflow-x: auto; white-space: pre-wrap;
      max-height: 400px; overflow-y: auto;
    }
  `],
})
export class JsonViewerComponent {
  data = input<any>();
  open = signal(false);
}
