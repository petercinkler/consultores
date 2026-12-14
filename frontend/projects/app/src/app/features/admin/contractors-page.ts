import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { ClpPipe, RutPipe, UfPipe } from 'ngx-chile';
import { documentTypeLabel } from '../../core/api/document-type';
import { Contractor } from '../profile/contractor.api';
import { AdminApi } from './admin.api';
import { ContractorDialog } from './contractor-dialog';
import { listState } from './list-state';

@Component({
  selector: 'app-contractors-page',
  imports: [
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    MatTableModule,
    ClpPipe,
    RutPipe,
    UfPipe,
  ],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.contractors">Consultores</h1>
      <span class="spacer"></span>
      <button mat-flat-button type="button" (click)="edit(null)">
        <mat-icon>person_add</mat-icon>
        <ng-container i18n="@@contractor.new">Nuevo consultor</ng-container>
      </button>
    </header>
    @if (list.loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    }
    @if (list.error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    }
    <div class="table-scroll">
      <table mat-table [dataSource]="list.rows()">
        <caption class="visually-hidden" i18n="@@nav.contractors">
          Consultores
        </caption>
        <ng-container matColumnDef="name">
          <th mat-header-cell *matHeaderCellDef i18n="@@profile.name">Nombre</th>
          <td mat-cell *matCellDef="let c">
            {{ c.displayName }}
            <span class="muted email">{{ c.email }}</span>
            @if (!c.enabled) {
              <span class="muted" i18n="@@contractor.disabled">(sin acceso)</span>
            }
          </td>
        </ng-container>
        <ng-container matColumnDef="rut">
          <th mat-header-cell *matHeaderCellDef i18n="@@client.rut">RUT</th>
          <td mat-cell *matCellDef="let c" class="nowrap">{{ c.rut | rut }}</td>
        </ng-container>
        <ng-container matColumnDef="document">
          <th mat-header-cell *matHeaderCellDef i18n="@@contractor.document">Documento</th>
          <td mat-cell *matCellDef="let c">{{ documentTypeLabel(c.documentType) }}</td>
        </ng-container>
        <ng-container matColumnDef="rate">
          <th mat-header-cell *matHeaderCellDef class="num" i18n="@@profile.rate">
            Tarifa por hora
          </th>
          <td mat-cell *matCellDef="let c" class="num nowrap">
            {{ c.rateCurrency === 'UF' ? (c.hourlyRate | uf: 4) : (c.hourlyRate | clp) }}
          </td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef>
            <span class="visually-hidden" i18n="@@common.actions">Acciones</span>
          </th>
          <td mat-cell *matCellDef="let c">
            <button
              mat-icon-button
              type="button"
              (click)="edit(c)"
              [attr.aria-label]="editLabel + ' ' + c.displayName"
            >
              <mat-icon>edit</mat-icon>
            </button>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns"></tr>
      </table>
    </div>
  `,
  styles: `
    .email {
      display: block;
      font: var(--mat-sys-body-small);
    }
    .nowrap {
      white-space: nowrap;
    }
    .num {
      text-align: end;
    }
  `,
})
export class ContractorsPage {
  private readonly api = inject(AdminApi);
  private readonly dialog = inject(MatDialog);

  protected readonly columns = ['name', 'rut', 'document', 'rate', 'actions'];
  protected readonly editLabel = $localize`:@@common.edit:Editar`;
  protected readonly documentTypeLabel = documentTypeLabel;
  protected readonly list = listState(() => this.api.contractors());

  protected edit(contractor: Contractor | null): void {
    this.dialog
      .open(ContractorDialog, { data: contractor, width: '36rem' })
      .afterClosed()
      .subscribe((saved) => saved && this.list.reload());
  }
}
