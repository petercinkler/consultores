import { DatePipe, DecimalPipe } from '@angular/common';
import {
  Component,
  ElementRef,
  LOCALE_ID,
  computed,
  effect,
  inject,
  input,
  untracked,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { formatHours, parseHours } from '../../core/time/hours';
import { addDays, displayDate, isMonday, mondayOf, todayIso } from '../../core/time/week';
import { StatusChip } from '../../shared/status-chip';
import { CellKey, TimesheetStore, cellKey } from './timesheet-store';

/**
 * The week grid: projects × days, keyboard editable. Arrow keys and Enter move between cells,
 * totals update as you type, and the week saves itself a moment after you stop.
 */
@Component({
  selector: 'app-timesheet-week',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    MatTooltipModule,
    StatusChip,
  ],
  providers: [TimesheetStore],
  templateUrl: './timesheet-week.html',
  styleUrl: './timesheet-week.scss',
  host: { '(window:beforeunload)': 'warnIfUnsaved($event)' },
})
export class TimesheetWeek {
  protected readonly store = inject(TimesheetStore);
  private readonly locale = inject(LOCALE_ID);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly snackBar = inject(MatSnackBar);

  /** Route parameter `:week`, a Monday as YYYY-MM-DD. */
  readonly week = input.required<string>();

  protected readonly monday = computed(() =>
    isMonday(this.week()) ? this.week() : mondayOf(todayIso()),
  );
  protected readonly previousWeek = computed(() => addDays(this.monday(), -7));
  protected readonly nextWeek = computed(() => addDays(this.monday(), 7));
  protected readonly thisWeek = mondayOf(todayIso());
  /** The API accepts up to next week; hide the arrow beyond it. */
  protected readonly canGoForward = computed(() => this.nextWeek() <= addDays(this.thisWeek, 7));
  protected readonly displayDate = displayDate;

  constructor() {
    effect(() => {
      const monday = this.monday();
      untracked(() => void this.store.flush().then(() => this.store.load(monday)));
    });
  }

  protected key(projectId: number, date: string): CellKey {
    return cellKey(projectId, date);
  }

  protected cellText(projectId: number, date: string): string {
    const key = cellKey(projectId, date);
    return this.store.invalidTextAt(key) ?? formatHours(this.store.hoursAt(key), this.locale);
  }

  protected commit(projectId: number, date: string, input: HTMLInputElement): void {
    const hours = parseHours(input.value);
    this.store.setCell(projectId, date, hours, input.value);
    if (hours !== null) {
      input.value = formatHours(hours, this.locale);
    }
  }

  /** Spreadsheet-style movement. Left and right only leave the cell at the edge of its text. */
  protected move(event: KeyboardEvent, row: number, col: number): void {
    const input = event.target as HTMLInputElement;
    const atStart = input.selectionStart === 0 && input.selectionEnd === 0;
    const atEnd = input.selectionStart === input.value.length;
    let target: [number, number] | null = null;
    switch (event.key) {
      case 'ArrowUp':
        target = [row - 1, col];
        break;
      case 'ArrowDown':
      case 'Enter':
        target = [row + 1, col];
        break;
      case 'ArrowLeft':
        target = atStart ? [row, col - 1] : null;
        break;
      case 'ArrowRight':
        target = atEnd ? [row, col + 1] : null;
        break;
    }
    if (!target) {
      return;
    }
    const next = this.host.nativeElement.querySelector<HTMLInputElement>(
      `input[data-row="${target[0]}"][data-col="${target[1]}"]`,
    );
    if (next) {
      event.preventDefault();
      next.focus();
      next.select();
    }
  }

  protected async submit(): Promise<void> {
    if (await this.store.submit()) {
      this.snackBar.open($localize`:@@week.submitted:Semana enviada a aprobación.`, undefined, {
        duration: 4000,
      });
    }
  }

  protected warnIfUnsaved(event: BeforeUnloadEvent): void {
    if (this.store.dirty()) {
      event.preventDefault();
    }
  }
}
