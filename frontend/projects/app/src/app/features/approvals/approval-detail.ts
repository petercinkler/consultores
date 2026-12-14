import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { problemMessage } from '../../core/api/problem-message';
import { displayDate, weekDays } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { ApprovalDetail as Detail, ApprovalsApi } from './approvals.api';
import { RejectDialog, RejectDialogData } from './reject-dialog';

/** One project's hours for one week, read only, with Aprobar and Rechazar. */
@Component({
  selector: 'app-approval-detail',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    StatusChip,
  ],
  template: `
    @if (loading()) {
      <mat-progress-bar
        mode="indeterminate"
        aria-label="Cargando"
        i18n-aria-label="@@common.loading"
      />
    } @else if (error(); as error) {
      <p class="error-text" role="alert">{{ error }}</p>
    } @else if (detail(); as d) {
      <header class="page-header">
        <h1 i18n="@@review.heading">Revisión de semana</h1>
        <app-status-chip [status]="d.approval.status" />
      </header>
      <dl class="facts">
        <dt i18n="@@approvals.col.contractor">Consultor</dt>
        <dd>{{ d.approval.contractorName }}</dd>
        <dt i18n="@@week.project">Proyecto</dt>
        <dd>{{ d.approval.projectName }} · {{ d.approval.clientName }}</dd>
        <dt i18n="@@timesheets.col.week">Semana</dt>
        <dd>
          {{ displayDate(d.approval.weekStart) | date: 'd MMM' : 'UTC' }} –
          {{ displayDate(days().at(-1)!) | date: 'd MMM y' : 'UTC' }}
        </dd>
      </dl>

      <div class="table-scroll">
        <table class="grid">
          <caption class="visually-hidden" i18n="@@review.caption">
            Horas por día
          </caption>
          <thead>
            <tr>
              @for (day of days(); track day) {
                <th scope="col">{{ displayDate(day) | date: 'EEE d' : 'UTC' }}</th>
              }
              <th scope="col" i18n="@@week.total">Total</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              @for (day of days(); track day) {
                <td>{{ hoursOn(day) ? (hoursOn(day) | number: '1.0-2') : '–' }}</td>
              }
              <td class="total">{{ d.approval.hours | number: '1.0-2' }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      @if (d.comment) {
        <p class="comment">
          <mat-icon aria-hidden="true">feedback</mat-icon>
          <span>{{ d.comment }}</span>
        </p>
      }
      @if (d.decidedBy) {
        <p class="muted" i18n="@@review.decidedBy">
          Resuelta por {{ d.decidedBy }} el {{ d.decidedAt | date: 'medium' }}
        </p>
      }

      @if (d.approval.status === 'PENDING') {
        <div class="actions">
          <button mat-stroked-button type="button" [disabled]="busy()" (click)="reject(d)">
            <mat-icon>close</mat-icon>
            <ng-container i18n="@@review.reject">Rechazar</ng-container>
          </button>
          <button mat-flat-button type="button" [disabled]="busy()" (click)="approve(d)">
            <mat-icon>check</mat-icon>
            <ng-container i18n="@@review.approve">Aprobar</ng-container>
          </button>
        </div>
      }
    }
    <p class="back"><a routerLink="/approvals" i18n="@@review.back">← Volver a aprobaciones</a></p>
  `,
  styles: `
    .facts {
      display: grid;
      grid-template-columns: max-content 1fr;
      gap: 0.25rem 1rem;
      dt {
        color: var(--mat-sys-on-surface-variant);
      }
      dd {
        margin: 0;
      }
    }
    .grid {
      border-collapse: collapse;
      margin: 1rem 0;
      th,
      td {
        padding: 0.5rem 0.75rem;
        border-bottom: 1px solid var(--mat-sys-outline-variant);
        text-align: end;
        font-variant-numeric: tabular-nums;
      }
      th {
        text-transform: capitalize;
        color: var(--mat-sys-on-surface-variant);
      }
      .total {
        font-weight: 600;
      }
    }
    .comment {
      display: flex;
      gap: 0.5rem;
      padding: 0.75rem 1rem;
      border-radius: 8px;
      background: var(--mat-sys-surface-container);
    }
    .actions {
      display: flex;
      gap: 0.75rem;
      justify-content: flex-end;
    }
    .back {
      margin-top: 2rem;
    }
  `,
})
export class ApprovalDetail {
  private readonly api = inject(ApprovalsApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  /** Route parameter. */
  readonly id = input.required<string>();

  protected readonly detail = signal<Detail | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly displayDate = displayDate;
  protected readonly days = computed(() => {
    const d = this.detail();
    return d ? weekDays(d.approval.weekStart) : [];
  });
  private readonly hoursByDay = computed(
    () => new Map((this.detail()?.cells ?? []).map((c) => [c.date, Number(c.hours)])),
  );

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => {
        this.loading.set(true);
        this.api
          .detail(id)
          .then((d) => this.detail.set(d))
          .catch((e: unknown) => this.error.set(problemMessage(e)))
          .finally(() => this.loading.set(false));
      });
    });
  }

  protected hoursOn(day: string): number {
    return this.hoursByDay().get(day) ?? 0;
  }

  protected approve(d: Detail): Promise<void> {
    return this.decide(
      () => this.api.approve(d.approval.id),
      $localize`:@@review.approved:Horas aprobadas.`,
    );
  }

  protected async reject(d: Detail): Promise<void> {
    const ref = this.dialog.open<RejectDialog, RejectDialogData, string>(RejectDialog, {
      data: { contractorName: d.approval.contractorName, projectName: d.approval.projectName },
      width: '32rem',
    });
    const comment = await firstValueFrom(ref.afterClosed());
    if (comment) {
      await this.decide(
        () => this.api.reject(d.approval.id, comment),
        $localize`:@@review.rejected:Semana devuelta al consultor.`,
      );
    }
  }

  private async decide(call: () => Promise<Detail>, done: string): Promise<void> {
    this.busy.set(true);
    try {
      this.detail.set(await call());
      this.snackBar.open(done, undefined, { duration: 4000 });
    } catch (e) {
      this.snackBar.open(problemMessage(e), undefined, { duration: 6000 });
    } finally {
      this.busy.set(false);
    }
  }
}
