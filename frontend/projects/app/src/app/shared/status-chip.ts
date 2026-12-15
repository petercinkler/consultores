import { Component, computed, input } from '@angular/core';
import {
  InvoiceStatus,
  ReviewStatus,
  SiiStatus,
  TimesheetStatus,
  invoiceStatusLabel,
  reviewStatusLabel,
  siiStatusLabel,
  timesheetStatusLabel,
} from '../core/api/status-labels';

export type ChipStatus = TimesheetStatus | ReviewStatus | InvoiceStatus | SiiStatus;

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
  readonly status = input.required<ChipStatus>();

  protected readonly label = computed(() => {
    const status = this.status();
    switch (status) {
      case 'PENDING':
        return reviewStatusLabel(status);
      case 'ISSUED':
      case 'PAID':
      case 'VOID':
        return invoiceStatusLabel(status);
      case 'ENVIADO':
      case 'ACEPTADO':
      case 'RECHAZADO':
        return siiStatusLabel(status);
      default:
        return timesheetStatusLabel(status);
    }
  });

  protected readonly tone = computed(() => {
    switch (this.status()) {
      case 'APPROVED':
      case 'PAID':
      case 'ACEPTADO':
        return 'ok';
      case 'REJECTED':
      case 'RECHAZADO':
        return 'bad';
      case 'SUBMITTED':
      case 'PENDING':
      case 'ISSUED':
      case 'ENVIADO':
        return 'info';
      default:
        return 'neutral';
    }
  });
}
