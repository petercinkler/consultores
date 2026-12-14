import { inject, LOCALE_ID, Pipe, PipeTransform } from '@angular/core';

/**
 * Unidad de Fomento amounts: `{{ 12.5 | uf }}` → `UF 12,50` (es-CL) or `UF 12.50` (en).
 * `{{ value | uf: 4 }}` shows 4 decimals (UF rates are often agreed with up to 4).
 */
@Pipe({ name: 'uf' })
export class UfPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | null | undefined, decimals = 2, locale: string = this.locale): string {
    if (value == null || Number.isNaN(value)) {
      return '';
    }
    return formatUf(value, locale, decimals);
  }
}

/** Keeps "UF" and the amount on one line. */
const NO_BREAK_SPACE = String.fromCharCode(0xa0);

export function formatUf(value: number, locale: string, decimals = 2): string {
  const number = new Intl.NumberFormat(locale, {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals,
  }).format(value);
  return `UF${NO_BREAK_SPACE}${number}`;
}
