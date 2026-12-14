import { addDays, isMonday, mondayOf, todayIso, weekDays } from './week';
import { formatHours, parseHours } from './hours';

describe('week dates', () => {
  it('finds the Monday of any day, across month and year ends', () => {
    expect(mondayOf('2026-12-14')).toBe('2026-12-14');
    expect(mondayOf('2026-12-20')).toBe('2026-12-14');
    expect(mondayOf('2027-01-01')).toBe('2026-12-28');
  });

  it('adds days and lists a week', () => {
    expect(addDays('2026-02-28', 1)).toBe('2026-03-01');
    expect(weekDays('2026-12-28').at(-1)).toBe('2027-01-03');
    expect(isMonday('2026-12-15')).toBe(false);
    expect(isMonday('nonsense')).toBe(false);
  });

  it('reads today from local calendar fields, not UTC', () => {
    expect(todayIso(new Date(2026, 11, 14, 23, 30))).toBe('2026-12-14');
  });
});

describe('hours', () => {
  it.each([
    ['', 0],
    ['8', 8],
    ['7,5', 7.5],
    ['7.25', 7.25],
    ['7:45', 7.75],
    [' 24 ', 24],
  ])('parses %j as %d', (text, hours) => expect(parseHours(text)).toBe(hours));

  it.each(['7,1', '25', '-1', '7:10', 'ocho', '1e1'])('rejects %j', (text) =>
    expect(parseHours(text)).toBeNull(),
  );

  it('formats in the page language', () => {
    expect(formatHours(7.5, 'es-CL')).toBe('7,5');
    expect(formatHours(7.5, 'en')).toBe('7.5');
    expect(formatHours(0, 'es-CL')).toBe('');
  });
});
