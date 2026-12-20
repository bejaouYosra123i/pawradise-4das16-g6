import { Component } from '@angular/core';

@Component({
  selector: 'app-paw-logo',
  template: `
    <svg width="36" height="36" viewBox="0 0 36 36" xmlns="http://www.w3.org/2000/svg">
      <ellipse cx="18" cy="22" rx="8" ry="7" fill="#EE7F45"/>
      <circle cx="11" cy="12" r="3.5" fill="#3FB4BC"/>
      <circle cx="25" cy="12" r="3.5" fill="#3FB4BC"/>
      <circle cx="6" cy="19" r="3" fill="#3FB4BC"/>
      <circle cx="30" cy="19" r="3" fill="#3FB4BC"/>
    </svg>
  `,
  styles: [`:host { display: inline-flex; align-items: center; }`],
})
export class PawLogoComponent {}
