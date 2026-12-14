import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { checkRut } from './rut';

/**
 * Error keys: `rutFormat` (not shaped like a RUT) or `rutCheckDigit` (well formed, wrong check
 * digit), so a message can say which part is wrong. Empty values pass; add `Validators.required`.
 */
export function rutValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const value: unknown = control.value;
    if (value == null || value === '') {
      return null;
    }
    const result = checkRut(String(value));
    return result.valid ? null : { [result.error]: true };
  };
}
