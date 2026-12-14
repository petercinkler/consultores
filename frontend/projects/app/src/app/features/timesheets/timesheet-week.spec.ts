import { registerLocaleData } from '@angular/common';
import localeEsCl from '@angular/common/locales/es-CL';
import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TimesheetWeek } from './timesheet-week';
import { TimesheetApi, Week } from './timesheet.api';

const MONDAY = '2026-12-07';

const WEEK: Week = {
  weekStart: MONDAY,
  id: 1,
  status: 'REJECTED',
  editable: true,
  version: 2,
  submittedAt: null,
  projects: [
    { id: 1, name: 'Core', clientName: 'Banco' },
    { id: 2, name: 'API', clientName: 'Fintech' },
  ],
  cells: [{ projectId: 1, date: MONDAY, hours: 7.5 }],
  reviews: [
    {
      id: 5,
      projectId: 1,
      projectName: 'Core',
      status: 'REJECTED',
      comment: 'El martes fue feriado',
      decidedBy: 'Rodrigo Soto',
      decidedAt: '2026-12-10T12:00:00Z',
    },
  ],
};

describe('TimesheetWeek', () => {
  beforeAll(() => registerLocaleData(localeEsCl));

  async function render() {
    TestBed.configureTestingModule({
      imports: [TimesheetWeek],
      providers: [
        provideRouter([]),
        { provide: LOCALE_ID, useValue: 'es-CL' },
        {
          provide: TimesheetApi,
          useValue: { week: vi.fn().mockResolvedValue(WEEK), save: vi.fn(), submit: vi.fn() },
        },
      ],
    });
    const fixture = TestBed.createComponent(TimesheetWeek);
    fixture.componentRef.setInput('week', MONDAY);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const cell = (el: HTMLElement, row: number, col: number) =>
    el.querySelector<HTMLInputElement>(`input[data-row="${row}"][data-col="${col}"]`)!;

  it('shows the grid with Chilean decimals, labels and the rejection comment', async () => {
    const el = await render();

    expect(el.querySelectorAll('tbody input')).toHaveLength(14);
    expect(cell(el, 0, 0).value).toBe('7,5');
    expect(cell(el, 0, 0).getAttribute('aria-label')).toBe('Core, lunes, 7 de diciembre de 2026');
    expect(el.textContent).toContain('El martes fue feriado');
    expect(el.textContent).toContain('Rechazada');
  });

  it('moves between cells with the arrow keys and Enter', async () => {
    const el = await render();
    const start = cell(el, 0, 1);
    start.focus();

    start.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown', bubbles: true }));
    expect(document.activeElement).toBe(cell(el, 1, 1));

    cell(el, 1, 1).dispatchEvent(
      new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }),
    );
    expect(document.activeElement).toBe(cell(el, 1, 2));

    cell(el, 1, 2).dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    expect(document.activeElement).toBe(cell(el, 1, 2)); // no row below: stays
  });

  it('marks unreadable hours as invalid', async () => {
    const el = await render();
    const input = cell(el, 1, 0);
    input.value = 'ocho';
    input.dispatchEvent(new Event('change'));
    TestBed.tick();

    expect(input.getAttribute('aria-invalid')).toBe('true');
    expect(el.textContent).toContain('cuartos de hora');
  });
});
