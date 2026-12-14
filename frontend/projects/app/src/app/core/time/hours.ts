/**
 * Parses what people type into an hours cell: `8`, `7,5` (Chilean decimal comma), `7.5` or
 * `7:30`. Empty means zero. Returns `null` when the text is not a quarter-hour step from 0 to 24.
 */
export function parseHours(text: string): number | null {
  const value = text.trim();
  if (value === '') {
    return 0;
  }
  let hours: number;
  const clock = /^(\d{1,2}):([0-5]\d)$/.exec(value);
  if (clock) {
    hours = Number(clock[1]) + Number(clock[2]) / 60;
  } else if (/^\d{1,2}([.,]\d{1,2})?$/.test(value)) {
    hours = Number(value.replace(',', '.'));
  } else {
    return null;
  }
  return hours <= 24 && Number.isInteger(hours * 4) ? hours : null;
}

/** Hours for an editable cell: `7,5` in Spanish, `7.5` in English, empty for zero. */
export function formatHours(hours: number, locale: string): string {
  return hours === 0
    ? ''
    : new Intl.NumberFormat(locale, { maximumFractionDigits: 2, useGrouping: false }).format(hours);
}
