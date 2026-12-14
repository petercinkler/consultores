import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { problemMessage } from '../../core/api/problem-message';
import { addDays, displayDate, mondayOf, todayIso } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { TimesheetApi, WeekSummary } from './timesheet.api';

/** The contractor's recent weeks, newest first, with a shortcut to this week. */
@Component({
  selector: 'app-timesheet-list',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    MatTableModule,
    StatusChip,
  ],
  template: `
    <header class="page-header">
      <h1 i18n="@@nav.timesheets">Mis horas</h1>
      <span class="spacer"></span>
      <a mat-flat-button [routerLink]="['/timesheets', thisWeek]">
        <mat-icon>edit_calendar</mat-icon>
        <ng-container i18n="@@timesheets.thisWeek">Registrar esta semana</ng-container>
      </a>
    </header>

    @if (loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    } @else if (error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    } @else if (weeks().length === 0) {
      <p class="muted" i18n="@@timesheets.empty">Aún no registras horas.</p>
    } @else {
      <div class="table-scroll">
        <table mat-table [dataSource]="weeks()">
          <caption class="visually-hidden" i18n="@@timesheets.caption">
            Tus semanas recientes
          </caption>
          <ng-container matColumnDef="week">
            <th mat-header-cell *matHeaderCellDef i18n="@@timesheets.col.week">Semana</th>
            <td mat-cell *matCellDef="let w">
              <a [routerLink]="['/timesheets', w.weekStart]">
                {{ displayDate(w.weekStart) | date: 'd MMM' : 'UTC' }} –
                {{ displayDate(end(w.weekStart)) | date: 'd MMM y' : 'UTC' }}
              </a>
            </td>
          </ng-container>
          <ng-container matColumnDef="hours">
            <th mat-header-cell *matHeaderCellDef class="num" i18n="@@timesheets.col.hours">
              Horas
            </th>
            <td mat-cell *matCellDef="let w" class="num">{{ w.totalHours | number: '1.0-2' }}</td>
          </ng-container>
          <ng-container matColumnDef="status">
            <th mat-header-cell *matHeaderCellDef i18n="@@common.status">Estado</th>
            <td mat-cell *matCellDef="let w"><app-status-chip [status]="w.status" /></td>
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
export class TimesheetList {
  private readonly api = inject(TimesheetApi);

  protected readonly columns = ['week', 'hours', 'status'];
  protected readonly thisWeek = mondayOf(todayIso());
  protected readonly displayDate = displayDate;
  protected readonly weeks = signal<WeekSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api
      .history()
      .then((weeks) => this.weeks.set(weeks))
      .catch((e: unknown) => this.error.set(problemMessage(e)))
      .finally(() => this.loading.set(false));
  }

  protected end(monday: string): string {
    return addDays(monday, 6);
  }
}
