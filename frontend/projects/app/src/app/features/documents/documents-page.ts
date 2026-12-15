import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { ClpPipe, RutPipe } from 'ngx-chile';
import { documentTypeLabel } from '../../core/api/document-type';
import { displayDate } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { listState } from '../admin/list-state';
import { InvoicesApi } from '../invoices/invoices.api';
import { SimulatedBadge } from '../invoices/simulated-badge';

/** Mis documentos: invoices that bill the contractor's hours, showing only their own part. */
@Component({
  selector: 'app-documents-page',
  imports: [
    DatePipe,
    DecimalPipe,
    MatProgressBarModule,
    MatTableModule,
    ClpPipe,
    RutPipe,
    StatusChip,
    SimulatedBadge,
  ],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.documents">Mis documentos</h1>
    </header>
    <p class="muted" i18n="@@documents.intro">
      Facturas y boletas emitidas que incluyen tus horas. Los montos son solo los de tus líneas.
    </p>
    @if (list.loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    } @else if (list.error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    } @else if (list.rows().length === 0) {
      <p class="muted" i18n="@@documents.empty">Aún no hay documentos con tus horas.</p>
    } @else {
      <div class="table-scroll">
        <table mat-table [dataSource]="list.rows()">
          <caption class="visually-hidden" i18n="@@nav.documents">
            Mis documentos
          </caption>
          <ng-container matColumnDef="document">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.col.type">Documento</th>
            <td mat-cell *matCellDef="let d">
              {{ typeLabel(d.documentType) }} N.º {{ d.number }}
              <div class="muted">{{ displayDate(d.issueDate) | date: 'mediumDate' : 'UTC' }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="client">
            <th mat-header-cell *matHeaderCellDef i18n="@@invoices.client">Cliente</th>
            <td mat-cell *matCellDef="let d">
              {{ d.clientName }}
              <div class="muted nowrap">{{ d.clientRut | rut }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="projects">
            <th mat-header-cell *matHeaderCellDef i18n="@@nav.projects">Proyectos</th>
            <td mat-cell *matCellDef="let d">{{ d.projects.join(', ') }}</td>
          </ng-container>
          <ng-container matColumnDef="hours">
            <th mat-header-cell *matHeaderCellDef class="num" i18n="@@timesheets.col.hours">
              Horas
            </th>
            <td mat-cell *matCellDef="let d" class="num">{{ d.hours | number: '1.0-2' }}</td>
          </ng-container>
          <ng-container matColumnDef="amount">
            <th mat-header-cell *matHeaderCellDef class="num" i18n="@@documents.amount">
              Tu monto
            </th>
            <td mat-cell *matCellDef="let d" class="num">{{ d.amountClp | clp }}</td>
          </ng-container>
          <ng-container matColumnDef="status">
            <th mat-header-cell *matHeaderCellDef i18n="@@common.status">Estado</th>
            <td mat-cell *matCellDef="let d" class="chips">
              <app-status-chip [status]="d.status" />
              <app-status-chip [status]="d.siiStatus" />
              <app-simulated-badge />
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columns"></tr>
          <tr mat-row *matRowDef="let row; columns: columns"></tr>
        </table>
      </div>
    }
  `,
  styles: `
    .num {
      text-align: end;
      font-variant-numeric: tabular-nums;
    }
    .nowrap {
      white-space: nowrap;
    }
    .chips {
      display: flex;
      flex-wrap: wrap;
      gap: 0.375rem;
      align-items: center;
      padding-block: 0.5rem;
    }
  `,
})
export class DocumentsPage {
  private readonly api = inject(InvoicesApi);
  protected readonly columns = ['document', 'client', 'projects', 'hours', 'amount', 'status'];
  protected readonly typeLabel = documentTypeLabel;
  protected readonly displayDate = displayDate;
  protected readonly list = listState(() => this.api.myDocuments());
}
