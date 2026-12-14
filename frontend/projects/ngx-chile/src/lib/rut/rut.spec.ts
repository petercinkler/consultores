import { FormControl } from '@angular/forms';
import vectors from '../../../../../../test-vectors/rut.json';
import {
  checkRut,
  cleanRut,
  computeRutCheckDigit,
  formatPartialRut,
  formatRut,
  isValidRut,
} from './rut';
import { RutPipe } from './rut.pipe';
import { rutValidator } from './rut.validator';

interface Vector {
  input: string;
  valid: boolean;
  normalized?: string;
  formatted?: string;
  error?: 'rutFormat' | 'rutCheckDigit';
  note?: string;
}

/** Same file the back end's RutTest reads. */
const cases = vectors.cases as Vector[];

describe('RUT (shared vectors)', () => {
  it.each(cases.map((c) => [c.note ? `${c.input} (${c.note})` : c.input, c] as const))(
    '%s',
    (_name, c) => {
      const result = checkRut(c.input);
      if (c.valid) {
        expect(result).toMatchObject({
          valid: true,
          normalized: c.normalized,
          formatted: c.formatted,
        });
      } else {
        expect(result).toEqual({ valid: false, error: c.error });
      }
    },
  );
});

describe('RUT helpers', () => {
  it('computes K and 0 check digits', () => {
    expect(computeRutCheckDigit(10000013)).toBe('K');
    expect(computeRutCheckDigit(10000004)).toBe('0');
  });

  it('formats, or leaves invalid input untouched', () => {
    expect(formatRut('123456785')).toBe('12.345.678-5');
    expect(formatRut('123')).toBe('123');
    expect(formatRut(null)).toBe('');
    expect(isValidRut('12.345.678-5')).toBe(true);
  });

  it('formats partial input while typing', () => {
    expect(formatPartialRut('')).toBe('');
    expect(formatPartialRut('1')).toBe('1');
    expect(formatPartialRut('1234')).toBe('123-4');
    expect(formatPartialRut('123456785')).toBe('12.345.678-5');
    expect(cleanRut(' 12.345.678-k ')).toBe('12345678K');
  });

  it('validator reports which part is wrong and ignores empty values', () => {
    const validate = rutValidator();
    expect(validate(new FormControl(''))).toBeNull();
    expect(validate(new FormControl(null))).toBeNull();
    expect(validate(new FormControl('12345678-5'))).toBeNull();
    expect(validate(new FormControl('12345678-0'))).toEqual({ rutCheckDigit: true });
    expect(validate(new FormControl('12A'))).toEqual({ rutFormat: true });
  });

  it('pipe formats for display', () => {
    expect(new RutPipe().transform('12345678-5')).toBe('12.345.678-5');
  });
});
