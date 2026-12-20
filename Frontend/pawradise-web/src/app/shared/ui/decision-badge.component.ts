import { Component, input, computed } from '@angular/core';

@Component({
  selector: 'app-decision-badge',
  template: `<span class="badge" [class]="badgeClass()">{{ value() }}</span>`,
  styles: [`:host { display: inline-block; }`],
})
export class DecisionBadgeComponent {
  value = input.required<string>();

  badgeClass = computed(() => {
    const v = (this.value() ?? '').toUpperCase();
    if (['READY', 'AUTO_ACCEPTED', 'PRIORITY', 'OK', 'CLOSED', 'ADOPTED', 'CRITICAL'].includes(v))
      return 'badge badge-green';
    if (['BLOCKED', 'AUTO_REJECTED', 'OVERDUE'].includes(v))
      return 'badge badge-red';
    return 'badge badge-orange';
  });
}
