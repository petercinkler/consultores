import { ClpPipe, formatClp } from './clp.pipe';
import { formatUf, UfPipe } from './uf.pipe';
import { TestBed } from '@angular/core/testing';
import { LOCALE_ID } from '@angular/core';

const NBSP = String.fromCharCode(0xa0);

describe('money formatting', () => {
  it('CLP has no decimals and uses the locale grouping', () => {
    expect(formatClp(1234567, 'es-CL')).toBe('$1.234.567');
    expect(formatClp(1234567, 'en')).toBe('$1,234,567');
    expect(formatClp(999.5, 'es-CL')).toBe('$1.000');
    // CLDR's es-CL currency pattern puts the sign after the symbol.
    expect(formatClp(-15000, 'es-CL')).toBe('$-15.000');
  });

  it('UF shows the unit and fixed decimals', () => {
    expect(formatUf(12.5, 'es-CL')).toBe(`UF${NBSP}12,50`);
    expect(formatUf(12.5, 'en')).toBe(`UF${NBSP}12.50`);
    expect(formatUf(39727.8512, 'es-CL', 4)).toBe(`UF${NBSP}39.727,8512`);
    expect(formatUf(39727.8512, 'en', 4)).toBe(`UF${NBSP}39,727.8512`);
  });

  it('pipes use the app locale and ignore empty values', () => {
    TestBed.configureTestingModule({ providers: [{ provide: LOCALE_ID, useValue: 'es-CL' }] });
    const clp = TestBed.runInInjectionContext(() => new ClpPipe());
    const uf = TestBed.runInInjectionContext(() => new UfPipe());
    expect(clp.transform(2832200)).toBe('$2.832.200');
    expect(clp.transform(null)).toBe('');
    expect(uf.transform(1.25)).toBe(`UF${NBSP}1,25`);
    expect(uf.transform(undefined)).toBe('');
  });

  it('pipes take an explicit locale over the app locale', () => {
    TestBed.configureTestingModule({ providers: [{ provide: LOCALE_ID, useValue: 'es-CL' }] });
    const clp = TestBed.runInInjectionContext(() => new ClpPipe());
    const uf = TestBed.runInInjectionContext(() => new UfPipe());
    expect(clp.transform(1234567, 'en')).toBe('$1,234,567');
    expect(uf.transform(12.5, 2, 'en')).toBe(`UF${NBSP}12.50`);
    expect(uf.transform(Number.NaN)).toBe('');
  });
});
