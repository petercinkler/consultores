import { convertRate, defaultDescription, isQuarterHours, lineAmount, round } from './invoice-math';

describe('invoice math', () => {
  it('converts rates between CLP and UF at the given UF value', () => {
    expect(convertRate(35000, 'CLP', 'CLP', null)).toBe(35000);
    expect(convertRate(35000, 'CLP', 'UF', 41014.68)).toBe(0.8534);
    expect(convertRate(0.9, 'UF', 'CLP', 41014.68)).toBe(36913);
    expect(convertRate(0.9, 'UF', 'CLP', null)).toBeNull();
  });

  it('rounds line amounts like the server', () => {
    expect(lineAmount(5.5, 35000, 'CLP')).toBe(192500);
    expect(lineAmount(10, 0.8534, 'UF')).toBe(8.534);
    expect(lineAmount(0.25, 0.33335, 'UF')).toBe(0.0833);
    expect(round(2.5, 0)).toBe(3);
    expect(round(1.00005, 4)).toBe(1.0001);
  });

  it('accepts quarter hours only', () => {
    expect(isQuarterHours(7.75)).toBe(true);
    expect(isQuarterHours(8)).toBe(true);
    expect(isQuarterHours(1.3)).toBe(false);
    expect(isQuarterHours(Number.NaN)).toBe(false);
  });

  it('describes a line by project, contractor and dates', () => {
    expect(defaultDescription('API de pagos', 'María', '2026-11-23', '2026-11-27')).toBe(
      'API de pagos — María (23/11–27/11)',
    );
    expect(defaultDescription('Core', 'Felipe', '2026-11-23', '2026-11-23')).toBe(
      'Core — Felipe (23/11)',
    );
  });
});
