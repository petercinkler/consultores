import { RateCurrency } from '../../core/api/document-type';

/**
 * The wizard's client-side preview. The server's InvoiceCalculator is authoritative: these figures
 * only give feedback while typing, and the review step shows the server's numbers.
 */

/** A contractor's agreed rate expressed in the invoice's currency. UF rates keep 4 decimals. */
export function convertRate(
  rate: number,
  from: RateCurrency,
  to: RateCurrency,
  ufValue: number | null,
): number | null {
  if (from === to) {
    return rate;
  }
  if (!ufValue || ufValue <= 0) {
    return null;
  }
  return to === 'UF' ? round(rate / ufValue, 4) : round(rate * ufValue, 0);
}

/** A line's amount in the invoice currency, rounded like the server: CLP to pesos, UF to 4 decimals. */
export function lineAmount(hours: number, rate: number, currency: RateCurrency): number {
  return round(hours * rate, currency === 'CLP' ? 0 : 4);
}

/** Quarter-hour steps, as the time entries and invoice lines require. */
export function isQuarterHours(hours: number): boolean {
  return Number.isFinite(hours) && Math.abs(hours * 4 - Math.round(hours * 4)) < 1e-9;
}

/** "API de pagos — María González (23/11–27/11)": the default text of a line. */
export function defaultDescription(
  projectName: string,
  contractorName: string,
  firstDate: string,
  lastDate: string,
): string {
  const short = (iso: string) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;
  const range =
    firstDate === lastDate ? short(firstDate) : `${short(firstDate)}–${short(lastDate)}`;
  return `${projectName} — ${contractorName} (${range})`;
}

/** Half away from zero, like Java's HALF_UP for positive amounts. */
export function round(value: number, decimals: number): number {
  const factor = 10 ** decimals;
  return Math.sign(value) * (Math.round(Math.abs(value) * factor + 1e-9) / factor);
}
