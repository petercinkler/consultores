import { AbstractControl } from '@angular/forms';

/**
 * The message for a RUT control's first error, for use inside `<mat-error>`. A plain function the
 * parent template calls, not a child component: form errors are not signals, so a child view
 * would not know to refresh when they change.
 */
export function rutErrorText(control: AbstractControl): string {
  if (control.hasError('required')) {
    return $localize`:@@rut.required:Ingresa el RUT.`;
  }
  if (control.hasError('rutCheckDigit')) {
    return $localize`:@@rut.checkDigit:El dígito verificador no coincide.`;
  }
  if (control.hasError('rutFormat')) {
    return $localize`:@@rut.format:Escribe un RUT como 12.345.678-5.`;
  }
  return (control.getError('server') as string | undefined) ?? '';
}
