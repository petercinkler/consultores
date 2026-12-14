/**
 * Chilean RUT (Rol Único Tributario) helpers. Same rules as the back end's `Rut` record; both
 * run the shared vectors in test-vectors/rut.json.
 *
 * Check digit: multiply the body's digits from the right by 2, 3, 4, 5, 6, 7, 2, 3…, sum, and
 * take 11 − (sum mod 11); 11 becomes "0" and 10 becomes "K".
 */

export type RutError = 'rutFormat' | 'rutCheckDigit';

export type RutCheck =
  | { valid: true; body: number; checkDigit: string; normalized: string; formatted: string }
  | { valid: false; error: RutError };

const MAX_BODY_DIGITS = 8;

export function computeRutCheckDigit(body: number): string {
  let sum = 0;
  let weight = 2;
  for (let rest = body; rest > 0; rest = Math.floor(rest / 10)) {
    sum += (rest % 10) * weight;
    weight = weight === 7 ? 2 : weight + 1;
  }
  const dv = 11 - (sum % 11);
  return dv === 11 ? '0' : dv === 10 ? 'K' : String(dv);
}

/** Validates and normalizes what a person typed: dots, spaces, hyphen and a lower-case k are fine. */
export function checkRut(input: string | null | undefined): RutCheck {
  if (input == null) {
    return { valid: false, error: 'rutFormat' };
  }
  const compact = input.replace(/[.\s]/g, '');
  let bodyText: string;
  let dvText: string;
  const hyphen = compact.indexOf('-');
  if (hyphen >= 0) {
    if (hyphen !== compact.lastIndexOf('-')) {
      return { valid: false, error: 'rutFormat' };
    }
    bodyText = compact.slice(0, hyphen);
    dvText = compact.slice(hyphen + 1);
  } else {
    if (compact.length < 2) {
      return { valid: false, error: 'rutFormat' };
    }
    bodyText = compact.slice(0, -1);
    dvText = compact.slice(-1);
  }
  const dv = dvText.toUpperCase();
  if (!/^\d+$/.test(bodyText) || !/^[0-9K]$/.test(dv)) {
    return { valid: false, error: 'rutFormat' };
  }
  const significant = bodyText.replace(/^0+/, '');
  if (significant.length === 0 || significant.length > MAX_BODY_DIGITS) {
    return { valid: false, error: 'rutFormat' };
  }
  const body = Number(significant);
  if (computeRutCheckDigit(body) !== dv) {
    return { valid: false, error: 'rutCheckDigit' };
  }
  return {
    valid: true,
    body,
    checkDigit: dv,
    normalized: `${body}-${dv}`,
    formatted: `${groupThousands(significant)}-${dv}`,
  };
}

export function isValidRut(input: string | null | undefined): boolean {
  return checkRut(input).valid;
}

/** `12345678-5` or `123456785` → `12.345.678-5`; anything that is not a valid RUT is returned as is. */
export function formatRut(input: string | null | undefined): string {
  const result = checkRut(input);
  return result.valid ? result.formatted : (input ?? '');
}

/** Keeps only digits and K (upper-cased): what remains of a RUT once separators are gone. */
export function cleanRut(input: string): string {
  return input.toUpperCase().replace(/[^0-9K]/g, '');
}

/**
 * Formats a RUT while it is being typed: the last character is taken as the check digit.
 * `"1234"` → `"123-4"`, `"123456785"` → `"12.345.678-5"`.
 */
export function formatPartialRut(clean: string): string {
  if (clean.length <= 1) {
    return clean;
  }
  return `${groupThousands(clean.slice(0, -1))}-${clean.slice(-1)}`;
}

function groupThousands(digits: string): string {
  return digits.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
}
