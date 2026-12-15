import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { ClpPipe, RutPipe } from 'ngx-chile';
import { debounceTime } from 'rxjs';
import { documentTypeLabel } from '../../core/api/document-type';
import { problemMessage } from '../../core/api/problem-message';
import { InvoiceStatus, invoiceStatusLabel } from '../../core/api/status-labels';
import { displayDate } from '../../core/time/week';
import { LocalizedPaginatorIntl } from '../../shared/paginator-intl';
import { StatusChip } from '../../shared/status-chip';
import { ClientOption, InvoiceFilter, InvoiceSummary, InvoicesApi } from './invoices.api';
import { SimulatedBadge } from './simulated-badge';

const PAGE_SIZE = 20;

/** Invoices the user may see, filtered by client, status and period. */
@Component({
  selector: 'app-invoice-list',
  providers: [{ provide: MatPaginatorIntl, useClass: LocalizedPaginatorIntl }],
  imports: [
    DatePipe,
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatSelectModule,
    MatTableModule,
    ClpPipe,
    RutPipe,
    StatusChip,
    SimulatedBadge,
  ],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.invoices">Facturas</h1>
      <span class="spacer"></span>
      <a mat-flat-button routerLink="new">
        <mat-icon>add</mat-icon>
        <ng-container i18n="@@invoices.new">Nueva factura</ng-container>
      </a>
    </header>

    <form class="filters" [formGroup]="filters" role="search">
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label i18n="@@invoices.client">Cliente</mat-label>
        <mat-select formControlName="clientId">
          <mat-option [value]="null" i18n="@@common.all">Todos</mat-option>
          @for (c of clients(); track c.id) {
            <mat-option [value]="c.id">{{ c.razonSocial }}</mat-option>
          }
        </mat-select>
      </mat-form-field>
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label i18n="@@common.status">Estado</mat-label>
        <mat-select formControlName="status">
          <mat-option [value]="null" i18n="@@common.all">Todos</mat-option>
          @for (s of statuses; track s) {
            <mat-option [value]="s">{{ statusLabel(s) }}</mat-option>
          }
        </mat-select>
      </mat-form-field>
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label i18n="@@invoices.from">Desde</mat-label>
        <input matInput type="date" formControlName="from" />
      </mat-form-field>
      <mat-form-field appearance="outline" subscriptSizing="dynamic">
        <mat-label i18n="@@invoices.to">Hasta</mat-label>
        <input matInput type="date" formControlName="to" />
      </mat-form-field>
    </form>

    @if (loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    }
    @if (error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    } @else if (!loading() && rows().length === 0) {
      <p class="muted" i18n="@@invoices.empty">No hay facturas con estos filtros.</p>
    } @else {
      <div class="table-scroll">
        <table mat-table [dataSource]="rows()">
          <caption class="visually-hidden" i18n="@@nav.invoices">
            Facturas
          </caption>
          <ng-container matColumnDef="number">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.col.number">N.º</th>
            <td mat-cell *matCellDef="let i">
              <a [routerLink]="[i.id]">{{ i.number }}</a>
            </td>
          </ng-container>
          <ng-container matColumnDef="client">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.client">Cliente</th>
            <td mat-cell *matCellDef="let i">
              {{ i.clientName }}
              <div class="muted nowrap">{{ i.clientRut | rut }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="period">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.col.period">Período</th>
            <td mat-cell *matCellDef="let i" class="nowrap">
              {{ displayDate(i.periodFrom) | date: 'd MMM' : 'UTC' }} –
              {{ displayDate(i.periodTo) | date: 'd MMM y' : 'UTC' }}
            </td>
          </ng-container>
          <ng-container matColumnDef="type">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.col.type">Documento</th>
            <td mat-cell *matCellDef="let i">
              <span class="doc">{{ typeLabel(i.documentType) }}</span>
              @if (i.currency === 'UF') {
                <span class="muted"> · UF</span>
              }
            </td>
          </ng-container>
          <ng-container matColumnDef="total">
            <th mat-header-cell *matHeaderCellDef class="num" i18n="@@totals.total">Total</th>
            <td mat-cell *matCellDef="let i" class="num">{{ i.total | clp }}</td>
          </ng-container>
          <ng-container matColumnDef="status">
            <th mat-header-cell *matHeaderCellDef i18n="@@common.status">Estado</th>
            <td mat-cell *matCellDef="let i"><app-status-chip [status]="i.status" /></td>
          </ng-container>
          <ng-container matColumnDef="sii">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.col.sii">SII</th>
            <td mat-cell *matCellDef="let i" class="sii">
              <app-status-chip [status]="i.siiStatus" />
              <app-simulated-badge />
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
      </div>
      <mat-paginator
        [length]="total()"
        [pageIndex]="page()"
        [pageSize]="pageSize"
        [hidePageSize]="true"
        (page)="onPage($event)"
      />
    }
  `,
  styles: `
    .filters {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      margin-bottom: 1rem;
    }
    .filters mat-form-field {
      width: 12rem;
    }
    @media (max-width: 40rem) {
      .filters mat-form-field {
        width: calc(50% - 0.375rem);
      }
    }
    .num {
      text-align: end;
      font-variant-numeric: tabular-nums;
    }
    .nowrap,
    .doc {
      white-space: nowrap;
    }
    .sii {
      display: flex;
      align-items: center;
      gap: 0.375rem;
      flex-wrap: wrap;
      padding-block: 0.5rem;
    }
  `,
})
export class InvoiceList {
  private readonly api = inject(InvoicesApi);

  protected readonly columns = ['number', 'client', 'period', 'type', 'total', 'status', 'sii'];
  protected readonly statuses: InvoiceStatus[] = ['ISSUED', 'PAID', 'VOID'];
  protected readonly statusLabel = invoiceStatusLabel;
  protected readonly typeLabel = documentTypeLabel;
  protected readonly displayDate = displayDate;
  protected readonly pageSize = PAGE_SIZE;

  protected readonly filters = inject(NonNullableFormBuilder).group({
    clientId: [null as number | null],
    status: [null as InvoiceStatus | null],
    from: [''],
    to: [''],
  });

  protected readonly clients = signal<ClientOption[]>([]);
  protected readonly rows = signal<InvoiceSummary[]>([]);
  protected readonly total = signal(0);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  /** Filters and page in one value, so a new filter (back to page 0) loads once. */
  private readonly query = signal<InvoiceFilter>({
    ...this.filters.getRawValue(),
    page: 0,
    size: PAGE_SIZE,
  });
  protected readonly page = computed(() => this.query().page);

  constructor() {
    this.api.clients().then(
      (c) => this.clients.set(c),
      () => this.clients.set([]),
    );
    this.filters.valueChanges
      .pipe(debounceTime(250), takeUntilDestroyed())
      .subscribe(() => this.query.set({ ...this.filters.getRawValue(), page: 0, size: PAGE_SIZE }));
    effect(() => {
      const query = this.query();
      untracked(() => this.load(query));
    });
  }

  protected onPage(event: PageEvent): void {
    this.query.update((q) => ({ ...q, page: event.pageIndex }));
  }

  private load(filter: InvoiceFilter): void {
    this.loading.set(true);
    this.api
      .list(filter)
      .then((p) => {
        this.rows.set(p.items);
        this.total.set(p.totalItems);
        this.error.set(null);
      })
      .catch((e: unknown) => this.error.set(problemMessage(e)))
      .finally(() => this.loading.set(false));
  }
}
