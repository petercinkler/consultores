import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { ClpPipe, UfPipe } from 'ngx-chile';
import { DocumentType, RateCurrency } from '../../core/api/document-type';
import { displayDate } from '../../core/time/week';

export interface TotalsView {
  documentType: DocumentType;
  currency: RateCurrency;
  ufDate: string | null;
  ufValue: number | null;
  taxPercent: number;
  subtotal: number;
  subtotalClp: number;
  iva: number;
  retencion: number;
  total: number;
  payable: number;
}

/** Neto, IVA and total for a factura; bruto, retención and líquido for a boleta de honorarios. */
@Component({
  selector: 'app-invoice-totals',
  imports: [ClpPipe, UfPipe, DecimalPipe, DatePipe],
  template: `
    @let t = totals();
    <dl class="totals">
      @if (t.documentType === 'FACTURA') {
        <dt i18n="@@totals.neto">Neto</dt>
        <dd>
          {{ t.subtotalClp | clp }}
          @if (t.currency === 'UF') {
            <span class="muted">({{ t.subtotal | uf: 4 }})</span>
          }
        </dd>
        <dt i18n="@@totals.iva">IVA ({{ t.taxPercent | number: '1.0-2' }} %)</dt>
        <dd>{{ t.iva | clp }}</dd>
        <dt class="strong" i18n="@@totals.total">Total</dt>
        <dd class="strong">{{ t.total | clp }}</dd>
      } @else {
        <dt i18n="@@totals.bruto">Bruto</dt>
        <dd>
          {{ t.subtotalClp | clp }}
          @if (t.currency === 'UF') {
            <span class="muted">({{ t.subtotal | uf: 4 }})</span>
          }
        </dd>
        <dt i18n="@@totals.retencion">Retención ({{ t.taxPercent | number: '1.0-2' }} %)</dt>
        <dd>−{{ t.retencion | clp }}</dd>
        <dt class="strong" i18n="@@totals.liquido">Líquido</dt>
        <dd class="strong">{{ t.payable | clp }}</dd>
      }
    </dl>
    @if (t.currency === 'UF' && t.ufDate) {
      <p class="muted uf" i18n="@@totals.ufSnapshot">
        Convertido a pesos con la UF del
        {{ displayDate(t.ufDate) | date: 'longDate' : 'UTC' }}: \${{ t.ufValue | number: '1.2-2' }}
      </p>
    }
    @if (t.documentType === 'BOLETA_HONORARIOS') {
      <p class="muted" i18n="@@totals.retencionNote">
        El cliente paga el líquido al emisor y entera la retención al SII.
      </p>
    }
  `,
  styles: `
    .totals {
      display: grid;
      grid-template-columns: auto auto;
      justify-content: end;
      column-gap: 2rem;
      row-gap: 0.25rem;
      margin: 0;
      font-variant-numeric: tabular-nums;
    }
    dt {
      text-align: start;
    }
    dd {
      margin: 0;
      text-align: end;
    }
    .strong {
      font-weight: 600;
      font: var(--mat-sys-title-medium);
    }
    p {
      text-align: end;
      margin: 0.5rem 0 0;
    }
  `,
})
export class InvoiceTotals {
  readonly totals = input.required<TotalsView>();
  protected readonly displayDate = displayDate;
}
