import { FormGroup } from '@angular/forms';
import { problemMessage, problemOf } from './problem-message';

/** Fields the API names in duplicate-key errors. */
const FIELD_BY_CODE: Record<string, string> = {
  'client.rut-taken': 'rut',
  'contractor.rut-taken': 'rut',
  'user.email-taken': 'email',
};

/**
 * Puts an API failure where the person will look: on the offending field when the API says which,
 * otherwise returns the message for a banner.
 */
export function applyServerErrors(form: FormGroup, error: unknown): string | null {
  const problem = problemOf(error);
  const field = problem?.code ? FIELD_BY_CODE[problem.code] : undefined;
  const control = field ? form.get(field) : null;
  if (control) {
    control.setErrors({ ...control.errors, server: problemMessage(error) });
    control.markAsTouched();
    return null;
  }
  for (const e of problem?.errors ?? []) {
    const c = form.get(e.field);
    if (c) {
      c.setErrors({ ...c.errors, server: e.message });
      c.markAsTouched();
    }
  }
  return problemMessage(error);
}
