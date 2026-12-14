import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { problemMessage } from '../../core/api/problem-message';
import { displayDate } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { Approval, ApprovalsApi } from './approvals.api';

@Component({
  selector: 'app-approval-list',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonToggleModule,
    MatProgressBarModule,
    MatTableModule,
    StatusChip,
  ],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.approvals">Aprobaciones</h1>
      <span class="spacer"></span>
      <mat-button-toggle-group
        [value]="pendingOnly()"
        (change)="pendingOnly.set($event.value)"
        aria-label="Filtro"
        i18n-aria-label="@@approvals.filter"
      >
        <mat-button-toggle [value]="true" i18n="@@approvals.pending">Pendientes</mat-button-toggle>
        <mat-button-toggle [value]="false" i18n="@@approvals.all">Todas</mat-button-toggle>
      </mat-button-toggle-group>
    </header>

    @if (loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    } @else if (error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    } @else if (items().length === 0) {
      <p class="muted" i18n="@@approvals.empty">No hay semanas por revisar.</p>
    } @else {
      <div class="table-scroll">
        <table mat-table [dataSource]="items()">
          <caption class="visually-hidden" i18n="@@approvals.caption">
            Semanas enviadas en tus proyectos
          </caption>
          <ng-container matColumnDef="week">
            <th mat-header-cell *matHeaderCellDef i18n="@@timesheets.col.week">Semana</th>
            <td mat-cell *matCellDef="let a">
              <a [routerLink]="['/approvals', a.id]">{{
                displayDate(a.weekStart) | date: 'd MMM y' : 'UTC'
              }}</a>
            </td>
          </ng-container>
          <ng-container matColumnDef="contractor">
            <th mat-header-cell *matHeaderCellDef i18n="@@approvals.col.contractor">Consultor</th>
            <td mat-cell *matCellDef="let a">{{ a.contractorName }}</td>
          </ng-container>
          <ng-container matColumnDef="project">
            <th mat-header-cell *matHeaderCellDef i18n="@@week.project">Proyecto</th>
            <td mat-cell *matCellDef="let a">
              {{ a.projectName }} <span class="muted">· {{ a.clientName }}</span>
            </td>
          </ng-container>
          <ng-container matColumnDef="hours">
            <th mat-header-cell *matHeaderCellDef class="num" i18n="@@timesheets.col.hours">
              Horas
            </th>
            <td mat-cell *matCellDef="let a" class="num">{{ a.hours | number: '1.0-2' }}</td>
          </ng-container>
          <ng-container matColumnDef="status">
            <th mat-header-cell *matHeaderCellDef i18n="@@common.status">Estado</th>
            <td mat-cell *matCellDef="let a"><app-status-chip [status]="a.status" /></td>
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
  `,
})
export class ApprovalList {
  private readonly api = inject(ApprovalsApi);

  protected readonly columns = ['week', 'contractor', 'project', 'hours', 'status'];
  protected readonly displayDate = displayDate;
  protected readonly pendingOnly = signal(true);
  protected readonly items = signal<Approval[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      const pendingOnly = this.pendingOnly();
      untracked(() => {
        this.loading.set(true);
        this.api
          .queue(pendingOnly)
          .then((items) => {
            this.items.set(items);
            this.error.set(null);
          })
          .catch((e: unknown) => this.error.set(problemMessage(e)))
          .finally(() => this.loading.set(false));
      });
    });
  }
}
