import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { TimesheetStore, cellKey } from './timesheet-store';
import { Cell, TimesheetApi, Week } from './timesheet.api';

const MONDAY = '2026-12-14';

function week(cells: Cell[] = [], version: number | null = null, extra: Partial<Week> = {}): Week {
  return {
    weekStart: MONDAY,
    id: version === null ? null : 1,
    status: 'DRAFT',
    editable: true,
    version,
    submittedAt: null,
    projects: [
      { id: 1, name: 'Core', clientName: 'Banco' },
      { id: 2, name: 'API', clientName: 'Fintech' },
    ],
    cells,
    reviews: [],
    ...extra,
  };
}

function problem(status: number, code: string) {
  return new HttpErrorResponse({ status, error: { status, code } });
}

describe('TimesheetStore', () => {
  let api: {
    week: ReturnType<typeof vi.fn>;
    save: ReturnType<typeof vi.fn>;
    submit: ReturnType<typeof vi.fn>;
  };
  let store: TimesheetStore;

  beforeEach(async () => {
    vi.useFakeTimers();
    api = { week: vi.fn(), save: vi.fn(), submit: vi.fn() };
    TestBed.configureTestingModule({
      providers: [TimesheetStore, { provide: TimesheetApi, useValue: api }],
    });
    store = TestBed.inject(TimesheetStore);
    api.week.mockResolvedValue(week([{ projectId: 1, date: MONDAY, hours: 8 }], 3));
    await store.load(MONDAY);
  });

  afterEach(() => vi.useRealTimers());

  it('totals rows, days and the week', () => {
    store.setCell(1, '2026-12-15', 7.5, '7,5');
    store.setCell(2, MONDAY, 2, '2');

    expect(store.dayTotals().get(MONDAY)).toBe(10);
    expect(store.projectTotals().get(1)).toBe(15.5);
    expect(store.weekTotal()).toBe(17.5);
  });

  it('updates at once and saves once after typing pauses', async () => {
    api.save.mockImplementation(async (_w: string, cells: Cell[], v: number) => week(cells, v + 1));
    store.setCell(1, MONDAY, 6, '6');
    store.setCell(2, MONDAY, 2, '2');

    expect(store.hoursAt(cellKey(1, MONDAY))).toBe(6);
    expect(store.saveState()).toBe('pending');
    expect(api.save).not.toHaveBeenCalled();

    await vi.advanceTimersByTimeAsync(TimesheetStore.SAVE_DELAY_MS);

    expect(api.save).toHaveBeenCalledTimes(1);
    expect(api.save.mock.calls[0][2]).toBe(3); // the version the client had
    expect(store.saveState()).toBe('saved');
    expect(store.week()?.version).toBe(4);
    expect(store.dirty()).toBe(false);
  });

  it('rolls an optimistic edit back when the save fails', async () => {
    api.save.mockRejectedValue(problem(422, 'timesheet.project-not-assigned'));
    store.setCell(2, MONDAY, 4, '4');
    expect(store.weekTotal()).toBe(12);

    await vi.advanceTimersByTimeAsync(TimesheetStore.SAVE_DELAY_MS);

    expect(store.weekTotal()).toBe(8);
    expect(store.saveState()).toBe('error');
    expect(store.message()).toContain('proyecto');
  });

  it('loads the server copy when someone else saved first', async () => {
    api.save.mockRejectedValue(problem(409, 'conflict.stale'));
    api.week.mockResolvedValue(week([{ projectId: 1, date: MONDAY, hours: 5 }], 9));
    store.setCell(1, MONDAY, 6, '6');

    await vi.advanceTimersByTimeAsync(TimesheetStore.SAVE_DELAY_MS);

    expect(store.hoursAt(cellKey(1, MONDAY))).toBe(5);
    expect(store.week()?.version).toBe(9);
    expect(store.saveState()).toBe('error');
    expect(store.message()).toBeTruthy();
  });

  it('keeps invalid text, holds saves, and blocks submit until fixed', async () => {
    store.setCell(1, '2026-12-15', null, '7,1');
    expect(store.invalidTextAt(cellKey(1, '2026-12-15'))).toBe('7,1');
    expect(store.hasProblems()).toBe(true);
    expect(store.canSubmit()).toBe(false);

    store.setCell(1, MONDAY, 20, '20');
    store.setCell(2, MONDAY, 5, '5');
    expect(store.overfullDays().has(MONDAY)).toBe(true);

    await vi.advanceTimersByTimeAsync(TimesheetStore.SAVE_DELAY_MS * 2);
    expect(api.save).not.toHaveBeenCalled();
  });

  it('saves pending edits before submitting', async () => {
    api.save.mockImplementation(async (_w: string, cells: Cell[], v: number) => week(cells, v + 1));
    api.submit.mockImplementation(async (_w: string, v: number) =>
      week(store.week()!.cells, v + 1, { status: 'SUBMITTED', editable: false }),
    );
    store.setCell(1, '2026-12-15', 8, '8');

    expect(await store.submit()).toBe(true);

    expect(api.save).toHaveBeenCalledTimes(1);
    expect(api.submit).toHaveBeenCalledWith(MONDAY, 4);
    expect(store.editable()).toBe(false);
    store.setCell(1, MONDAY, 1, '1');
    expect(store.hoursAt(cellKey(1, MONDAY))).toBe(8); // read-only now
  });
});
