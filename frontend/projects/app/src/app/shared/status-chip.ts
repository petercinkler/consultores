import { Component, computed, input } from '@angular/core';
import {
  ReviewStatus,
  TimesheetStatus,
  reviewStatusLabel,
  timesheetStatusLabel,
} from '../core/api/status-labels';

/** A small colored label. Colour is never the only cue: the text says the status. */
@Component({
  selector: 'app-status-chip',
  template: `<span class="chip" [class]="'chip ' + tone()">{{ label() }}</span>`,
  styles: `
    .chip {
      display: inline-block;
      padding: 0.125rem 0.625rem;
      border-radius: 999px;
      font: var(--mat-sys-label-medium);
      white-space: nowrap;
    }
    .neutral {
      background: var(--mat-sys-surface-container-highest);
      color: var(--mat-sys-on-surface);
    }
    .info {
      background: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }
    .ok {
      background: #c8e6c9;
      color: #1b5e20;
    }
    .bad {
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }
  `,
})
export class StatusChip {
  readonly status = input.required<TimesheetStatus | ReviewStatus>();

  protected readonly label = computed(() => {
    const status = this.status();
    return status === 'PENDING' ? reviewStatusLabel(status) : timesheetStatusLabel(status);
  });

  protected readonly tone = computed(() => {
    switch (this.status()) {
      case 'APPROVED':
        return 'ok';
      case 'REJECTED':
        return 'bad';
      case 'SUBMITTED':
      case 'PENDING':
        return 'info';
      default:
        return 'neutral';
    }
  });
}
