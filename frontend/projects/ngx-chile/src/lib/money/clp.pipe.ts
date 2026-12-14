import { inject, LOCALE_ID, Pipe, PipeTransform } from '@angular/core';

/**
 * Chilean pesos have no decimals: `{{ 1234567 | clp }}` → `$1.234.567` (es-CL) or `$1,234,567` (en).
 * Fractions are rounded half away from zero, as Intl does.
 */
@Pipe({ name: 'clp' })
export class ClpPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | null | undefined, locale: string = this.locale): string {
    if (value == null || Number.isNaN(value)) {
      return '';
    }
    return formatClp(value, locale);
  }
}

export function formatClp(value: number, locale: string): string {
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency: 'CLP',
    currencyDisplay: 'narrowSymbol',
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
  }).format(value);
}
