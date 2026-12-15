import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { problemMessage } from '../../core/api/problem-message';
import { displayDate, todayIso } from '../../core/time/week';
import { AdminApi, TaxKind, TaxRate } from './admin.api';
import { listState } from './list-state';
import { TaxRateDialog } from './tax-rate-dialog';
import { taxKindLabel } from './tax-labels';

/** Impuestos y UF: rates by validity period, and the UF values cached lately. */
@Component({
  selector: 'app-tax-page',
  imports: [DatePipe, DecimalPipe, MatButtonModule, MatIconModule, MatProgressBarModule],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.tax">Impuestos y UF</h1>
      <span class="spacer"></span>
      <button mat-flat-button type="button" (click)="add()">
        <mat-icon>add</mat-icon>
        <ng-container i18n="@@tax.add">Agregar tasa</ng-container>
      </button>
    </header>
    @if (rates.loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    }
    @if (rates.error() ?? actionError(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    }

    @for (kind of kinds; track kind) {
      <section [attr.aria-labelledby]="'h-' + kind">
        <h2 [id]="'h-' + kind">{{ kindLabel(kind) }}</h2>
        <div class="table-scroll">
          <table class="data">
            <thead>
              <tr>
                <th scope="col" class="num" i18n="@@tax.rate">Tasa (%)</th>
                <th scope="col" i18n="@@tax.validFrom">Vigente desde</th>
                <th scope="col" i18n="@@tax.validToShort">Hasta</th>
                <th scope="col" i18n="@@tax.legalBasis">Base legal</th>
                <th scope="col">
                  <span class="visually-hidden" i18n="@@common.actions">Acciones</span>
                </th>
              </tr>
            </thead>
            <tbody>
              @for (r of byKind()[kind]; track r.id) {
                <tr [class.current]="isCurrent(r)">
                  <td class="num">{{ r.rate | number: '1.2-2' }} %</td>
                  <td>{{ displayDate(r.validFrom) | date: 'mediumDate' : 'UTC' }}</td>
                  <td>
                    @if (r.validTo) {
                      {{ displayDate(r.validTo) | date: 'mediumDate' : 'UTC' }}
                    } @else {
                      <span class="muted" i18n="@@tax.open">sin término</span>
                    }
                    @if (isCurrent(r)) {
                      <strong class="tag" i18n="@@tax.current">vigente</strong>
                    }
                  </td>
                  <td>{{ r.legalBasis }}</td>
                  <td>
                    @if (r.validFrom > today) {
                      <button
                        mat-icon-button
                        type="button"
                        (click)="remove(r)"
                        [attr.aria-label]="deleteLabel + ' ' + (r.rate | number: '1.2-2') + ' %'"
                      >
                        <mat-icon>delete</mat-icon>
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    }

    <section aria-labelledby="h-uf">
      <h2 id="h-uf" i18n="@@tax.ufHeading">Valores recientes de la UF</h2>
      @if (uf.error(); as error) {
        <p class="error-text" role="alert">{{ error }}</p>
      }
      <div class="table-scroll uf">
        <table class="data">
          <thead>
            <tr>
              <th scope="col" i18n="@@tax.date">Fecha</th>
              <th scope="col" class="num" i18n="@@tax.value">Valor</th>
              <th scope="col" i18n="@@tax.source">Fuente</th>
            </tr>
          </thead>
          <tbody>
            @for (v of uf.rows(); track v.date) {
              <tr>
                <td>{{ displayDate(v.date) | date: 'mediumDate' : 'UTC' }}</td>
                <td class="num">\${{ v.value | number: '1.2-2' }}</td>
                <td>{{ v.source }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="3" class="muted" i18n="@@tax.ufEmpty">
                  Aún no hay valores guardados.
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `,
  styles: `
    section {
      margin-bottom: 2rem;
    }
    h2 {
      font: var(--mat-sys-title-medium);
    }
    .data {
      border-collapse: collapse;
      min-width: min(40rem, 100%);
    }
    .data th,
    .data td {
      padding: 0.375rem 0.75rem;
      border-bottom: 1px solid var(--mat-sys-outline-variant);
      text-align: start;
    }
    .num {
      text-align: end !important;
      font-variant-numeric: tabular-nums;
    }
    .current {
      background: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }
    .tag {
      margin-inline-start: 0.5rem;
      font: var(--mat-sys-label-medium);
    }
    .uf .data {
      min-width: 20rem;
    }
  `,
})
export class TaxPage {
  private readonly api = inject(AdminApi);
  private readonly dialog = inject(MatDialog);

  protected readonly kinds: TaxKind[] = ['IVA', 'RETENCION_HONORARIOS'];
  protected readonly kindLabel = taxKindLabel;
  protected readonly displayDate = displayDate;
  protected readonly today = todayIso();
  protected readonly deleteLabel = $localize`:@@tax.delete:Eliminar tasa`;
  protected readonly actionError = signal<string | null>(null);

  protected readonly rates = listState(() => this.api.taxRates());
  protected readonly uf = listState(() => this.api.recentUf());
  /** Newest first within each kind. */
  protected readonly byKind = computed(() => {
    const sorted = [...this.rates.rows()].sort((a, b) => b.validFrom.localeCompare(a.validFrom));
    return {
      IVA: sorted.filter((r) => r.kind === 'IVA'),
      RETENCION_HONORARIOS: sorted.filter((r) => r.kind === 'RETENCION_HONORARIOS'),
    } satisfies Record<TaxKind, TaxRate[]>;
  });

  protected isCurrent(r: TaxRate): boolean {
    return r.validFrom <= this.today && (r.validTo === null || r.validTo > this.today);
  }

  protected add(): void {
    this.dialog
      .open(TaxRateDialog, { width: '34rem' })
      .afterClosed()
      .subscribe((saved) => saved && this.rates.reload());
  }

  protected async remove(rate: TaxRate): Promise<void> {
    const question = $localize`:@@tax.deleteConfirm:¿Eliminar la tasa de ${rate.rate}:rate: % desde ${rate.validFrom}:from:?`;
    if (!window.confirm(question)) {
      return;
    }
    this.actionError.set(null);
    try {
      await this.api.deleteTaxRate(rate.id);
      await this.rates.reload();
    } catch (e) {
      this.actionError.set(problemMessage(e));
    }
  }
}
