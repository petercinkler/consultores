import { Injectable, computed, inject, signal } from '@angular/core';
import { problemMessage, problemOf } from '../../core/api/problem-message';
import { weekDays } from '../../core/time/week';
import { Cell, TimesheetApi, Week } from './timesheet.api';

export type SaveState = 'idle' | 'pending' | 'saving' | 'saved' | 'error';

/** `projectId|date`: one cell of the grid. */
export type CellKey = `${number}|${string}`;
export const cellKey = (projectId: number, date: string): CellKey => `${projectId}|${date}`;

const MAX_DAY = 24;

/**
 * State of the week editor, in signals. Edits are optimistic: the grid and its totals change at
 * once, and a debounced save follows. If the save fails the grid goes back to what the server last
 * confirmed; if someone saved the week meanwhile (409), the server's copy is loaded.
 *
 * Provided by the week page, so each visit starts clean.
 */
@Injectable()
export class TimesheetStore {
  private readonly api = inject(TimesheetApi);

  /** How long typing may pause before a save. */
  static readonly SAVE_DELAY_MS = 800;

  private readonly server = signal<Week | null>(null);
  private readonly hours = signal<ReadonlyMap<CellKey, number>>(new Map());
  private readonly invalidTexts = signal<ReadonlyMap<CellKey, string>>(new Map());

  readonly loading = signal(false);
  readonly loadError = signal<string | null>(null);
  readonly saveState = signal<SaveState>('idle');
  readonly message = signal<string | null>(null);
  readonly submitting = signal(false);

  readonly week = this.server.asReadonly();
  readonly days = computed(() => {
    const week = this.server();
    return week ? weekDays(week.weekStart) : [];
  });
  readonly projects = computed(() => this.server()?.projects ?? []);
  readonly editable = computed(() => this.server()?.editable ?? false);
  readonly rejections = computed(() =>
    (this.server()?.reviews ?? []).filter((r) => r.status === 'REJECTED'),
  );

  readonly dayTotals = computed(() => {
    const totals = new Map<string, number>(this.days().map((d) => [d, 0]));
    for (const [key, h] of this.hours()) {
      const date = key.slice(key.indexOf('|') + 1);
      totals.set(date, (totals.get(date) ?? 0) + h);
    }
    return totals;
  });

  readonly projectTotals = computed(() => {
    const totals = new Map<number, number>();
    for (const [key, h] of this.hours()) {
      const projectId = Number(key.slice(0, key.indexOf('|')));
      totals.set(projectId, (totals.get(projectId) ?? 0) + h);
    }
    return totals;
  });

  readonly weekTotal = computed(() => [...this.hours().values()].reduce((a, b) => a + b, 0));

  /** Days over 24 h: shown in red, and nothing is saved until they are fixed. */
  readonly overfullDays = computed(
    () => new Set([...this.dayTotals()].filter(([, h]) => h > MAX_DAY).map(([d]) => d)),
  );

  readonly hasProblems = computed(
    () => this.invalidTexts().size > 0 || this.overfullDays().size > 0,
  );

  readonly dirty = computed(() => !sameHours(this.hours(), toMap(this.server()?.cells ?? [])));

  readonly canSubmit = computed(
    () =>
      this.editable() &&
      this.weekTotal() > 0 &&
      !this.hasProblems() &&
      !this.submitting() &&
      this.saveState() !== 'error',
  );

  private timer: ReturnType<typeof setTimeout> | null = null;
  private inFlight: Promise<void> | null = null;

  async load(weekStart: string): Promise<void> {
    this.cancelTimer();
    this.loading.set(true);
    this.loadError.set(null);
    try {
      this.accept(await this.api.week(weekStart));
      this.saveState.set('idle');
      this.message.set(null);
    } catch (error) {
      this.server.set(null);
      this.loadError.set(problemMessage(error));
    } finally {
      this.loading.set(false);
    }
  }

  hoursAt(key: CellKey): number {
    return this.hours().get(key) ?? 0;
  }

  /** Text the person typed that is not valid hours, kept so they can fix it. */
  invalidTextAt(key: CellKey): string | undefined {
    return this.invalidTexts().get(key);
  }

  /** A cell edit. `hours` is null when `text` could not be read as hours. */
  setCell(projectId: number, date: string, hours: number | null, text: string): void {
    if (!this.editable()) {
      return;
    }
    const key = cellKey(projectId, date);
    this.invalidTexts.update((m) => withEntry(m, key, hours === null ? text : undefined));
    if (hours !== null && hours !== this.hoursAt(key)) {
      this.hours.update((m) => withEntry(m, key, hours === 0 ? undefined : hours));
    }
    this.scheduleSave();
  }

  /** Saves now if there is anything to save, and waits for it. */
  async flush(): Promise<void> {
    this.cancelTimer();
    if (this.inFlight) {
      await this.inFlight;
    }
    if (this.dirty() && !this.hasProblems()) {
      await this.save();
    }
  }

  async submit(): Promise<boolean> {
    if (!this.canSubmit()) {
      return false;
    }
    this.submitting.set(true);
    try {
      await this.flush();
      if (this.saveState() === 'error' || this.dirty()) {
        return false;
      }
      const week = this.server()!;
      this.accept(await this.api.submit(week.weekStart, week.version));
      this.message.set(null);
      return true;
    } catch (error) {
      await this.handleFailure(error);
      return false;
    } finally {
      this.submitting.set(false);
    }
  }

  private scheduleSave(): void {
    this.cancelTimer();
    if (this.hasProblems()) {
      this.saveState.set('idle'); // nothing is saved until the red cells are fixed
      return;
    }
    if (!this.dirty()) {
      return;
    }
    this.saveState.set('pending');
    this.timer = setTimeout(() => void this.flush(), TimesheetStore.SAVE_DELAY_MS);
  }

  private cancelTimer(): void {
    if (this.timer !== null) {
      clearTimeout(this.timer);
      this.timer = null;
    }
  }

  private save(): Promise<void> {
    const week = this.server();
    if (!week) {
      return Promise.resolve();
    }
    const sent = this.hours();
    this.saveState.set('saving');
    this.inFlight = this.api
      .save(week.weekStart, toCells(sent), week.version)
      .then((saved) => {
        const typedMeanwhile = this.hours() !== sent;
        this.server.set(saved);
        if (typedMeanwhile) {
          this.scheduleSave(); // keep the newer local edits and save them too
        } else {
          this.hours.set(toMap(saved.cells));
          this.saveState.set('saved');
        }
        this.message.set(null);
      })
      .catch((error: unknown) => this.handleFailure(error))
      .finally(() => (this.inFlight = null));
    return this.inFlight;
  }

  private async handleFailure(error: unknown): Promise<void> {
    this.saveState.set('error');
    this.message.set(problemMessage(error));
    const week = this.server();
    if (problemOf(error)?.code === 'conflict.stale' && week) {
      const message = this.message();
      await this.load(week.weekStart);
      this.saveState.set('error');
      this.message.set(message);
    } else if (week) {
      this.hours.set(toMap(week.cells)); // roll the optimistic edit back
    }
  }

  private accept(week: Week): void {
    this.server.set(week);
    this.hours.set(toMap(week.cells));
    this.invalidTexts.set(new Map());
  }
}

function toMap(cells: readonly Cell[]): Map<CellKey, number> {
  return new Map(cells.map((c) => [cellKey(c.projectId, c.date), Number(c.hours)]));
}

function toCells(hours: ReadonlyMap<CellKey, number>): Cell[] {
  return [...hours].map(([key, h]) => {
    const split = key.indexOf('|');
    return { projectId: Number(key.slice(0, split)), date: key.slice(split + 1), hours: h };
  });
}

function sameHours(a: ReadonlyMap<CellKey, number>, b: ReadonlyMap<CellKey, number>): boolean {
  return a.size === b.size && [...a].every(([k, v]) => b.get(k) === v);
}

function withEntry<V>(map: ReadonlyMap<CellKey, V>, key: CellKey, value: V | undefined) {
  const next = new Map(map);
  if (value === undefined) {
    next.delete(key);
  } else {
    next.set(key, value);
  }
  return next;
}
