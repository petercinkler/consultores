import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { RutPipe } from 'ngx-chile';
import { AdminApi, Client } from './admin.api';
import { ClientDialog } from './client-dialog';
import { listState } from './list-state';

@Component({
  selector: 'app-clients-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, MatTableModule, RutPipe],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.clients">Clientes</h1>
      <span class="spacer"></span>
      <button mat-flat-button type="button" (click)="edit(null)">
        <mat-icon>add</mat-icon>
        <ng-container i18n="@@client.new">Nuevo cliente</ng-container>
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
        <caption class="visually-hidden" i18n="@@nav.clients">
          Clientes
        </caption>
        <ng-container matColumnDef="razonSocial">
          <th mat-header-cell *matHeaderCellDef i18n="@@client.razonSocial">Razón social</th>
          <td mat-cell *matCellDef="let c">
            {{ c.razonSocial }}
            @if (!c.active) {
              <span class="muted" i18n="@@common.inactive">(inactivo)</span>
            }
          </td>
        </ng-container>
        <ng-container matColumnDef="rut">
          <th mat-header-cell *matHeaderCellDef i18n="@@client.rut">RUT</th>
          <td mat-cell *matCellDef="let c" class="nowrap">{{ c.rut | rut }}</td>
        </ng-container>
        <ng-container matColumnDef="giro">
          <th mat-header-cell *matHeaderCellDef i18n="@@client.giro">Giro</th>
          <td mat-cell *matCellDef="let c">{{ c.giro }}</td>
        </ng-container>
        <ng-container matColumnDef="comuna">
          <th mat-header-cell *matHeaderCellDef i18n="@@client.comuna">Comuna</th>
          <td mat-cell *matCellDef="let c">{{ c.comuna }}</td>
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
              [attr.aria-label]="editLabel + ' ' + c.razonSocial"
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
    .nowrap {
      white-space: nowrap;
    }
  `,
})
export class ClientsPage {
  private readonly api = inject(AdminApi);
  private readonly dialog = inject(MatDialog);

  protected readonly columns = ['razonSocial', 'rut', 'giro', 'comuna', 'actions'];
  protected readonly editLabel = $localize`:@@common.edit:Editar`;
  protected readonly list = listState(() => this.api.clients());

  protected edit(client: Client | null): void {
    this.dialog
      .open(ClientDialog, { data: client, width: '36rem' })
      .afterClosed()
      .subscribe((saved) => saved && this.list.reload());
  }
}
