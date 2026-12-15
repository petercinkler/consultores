import { Component } from '@angular/core';

/** Marks anything from the simulated SII: no real electronic document is ever sent. */
@Component({
  selector: 'app-simulated-badge',
  template: `<span
    class="badge"
    title="Simulación: no se envía ningún documento real al SII"
    i18n-title="@@sii.simulatedHint"
    i18n="@@sii.simulated"
    >SIMULADO</span
  >`,
  styles: `
    .badge {
      display: inline-block;
      padding: 0 0.375rem;
      border: 1px dashed var(--mat-sys-outline);
      border-radius: 0.25rem;
      font: var(--mat-sys-label-small);
      letter-spacing: 0.06em;
      color: var(--mat-sys-on-surface-variant);
      white-space: nowrap;
    }
  `,
})
export class SimulatedBadge {}
