# ngx-chile

Angular helpers for Chilean business data: a RUT input with check-digit validation, a RUT validator and pipe, and CLP and UF formatting that follows the app's locale.

```bash
npm install ngx-chile
```

Requires Angular 22 and Angular Material 22 (the RUT input is a Material form field control). Standalone components and pipes, no module to import, no styles to add.

| What      | Name                                                                                               | Example                                              |
| --------- | -------------------------------------------------------------------------------------------------- | ---------------------------------------------------- |
| Component | `<ngx-chile-rut>` (`NgxChileRut`)                                                                  | Input that formats while typing and validates itself |
| Validator | `rutValidator()`                                                                                   | For a plain `<input>` or any form control            |
| Pipe      | `rut` (`RutPipe`)                                                                                  | `12345678-5` → `12.345.678-5`                        |
| Pipe      | `clp` (`ClpPipe`)                                                                                  | `1234567` → `$1.234.567` (es-CL), `$1,234,567` (en)  |
| Pipe      | `uf` (`UfPipe`)                                                                                    | `12.5` → `UF 12,50` (es-CL), `UF 12.50` (en)         |
| Functions | `checkRut`, `isValidRut`, `formatRut`, `cleanRut`, `computeRutCheckDigit`, `formatClp`, `formatUf` | The same logic for TypeScript                        |

## RUT input

```ts
import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { NgxChileRut } from 'ngx-chile';

@Component({
  selector: 'app-client-form',
  imports: [ReactiveFormsModule, MatFormFieldModule, NgxChileRut],
  template: `
    <form [formGroup]="form">
      <mat-form-field>
        <mat-label>RUT</mat-label>
        <ngx-chile-rut formControlName="rut" required />
        <mat-hint>12.345.678-5</mat-hint>
        @if (form.controls.rut.hasError('rutCheckDigit')) {
          <mat-error>El dígito verificador no coincide.</mat-error>
        } @else if (form.controls.rut.hasError('rutFormat')) {
          <mat-error>Escribe un RUT, por ejemplo 12.345.678-5.</mat-error>
        }
      </mat-form-field>
    </form>
  `,
})
export class ClientForm {
  readonly form = inject(NonNullableFormBuilder).group({ rut: [''] });
}
```

- Formats while you type (`123456785` → `12.345.678-5`) and keeps the caret where you were typing.
- Accepts pasted RUTs with or without dots, with spaces, or with a lower-case `k`.
- The form value is the normalized RUT, such as `12345678-5`, or `null` when empty.
- Validates by itself: no need to add `rutValidator()`. The errors are `rutFormat` (not shaped like a RUT) and `rutCheckDigit` (wrong check digit), so a message can say which part is wrong. Add `Validators.required` (or the `required` attribute) if the field is mandatory.
- Works inside `<mat-form-field>` like `matInput`: the label points to the input, hints and errors are linked through `aria-describedby`, and `aria-invalid` and the disabled state follow the form control.
- Inputs: `placeholder`, `required`, `disabled`.

## RUT without the component

```ts
import { FormControl, Validators } from '@angular/forms';
import { checkRut, formatRut, isValidRut, rutValidator } from 'ngx-chile';

checkRut('12.345.678-5');
// { valid: true, body: 12345678, checkDigit: '5', normalized: '12345678-5', formatted: '12.345.678-5' }
checkRut('12.345.678-0'); // { valid: false, error: 'rutCheckDigit' }
checkRut('hola'); // { valid: false, error: 'rutFormat' }

isValidRut('12345678-5'); // true
formatRut('123456785'); // '12.345.678-5' (anything that is not a valid RUT comes back unchanged)

const rut = new FormControl('', [Validators.required, rutValidator()]);
```

In a template, import `RutPipe`:

```html
{{ client.rut | rut }}
<!-- 12.345.678-5 -->
```

## CLP and UF

Import `ClpPipe` and `UfPipe`. Both format numbers for the app's `LOCALE_ID`; a locale can also be passed explicitly.

| Template                     | es-CL            | en               |
| ---------------------------- | ---------------- | ---------------- |
| `{{ 1234567 \| clp }}`       | `$1.234.567`     | `$1,234,567`     |
| `{{ 12.5 \| uf }}`           | `UF 12,50`       | `UF 12.50`       |
| `{{ 39727.8512 \| uf: 4 }}`  | `UF 39.727,8512` | `UF 39,727.8512` |
| `{{ 12.5 \| uf: 2 : 'en' }}` | `UF 12.50`       | `UF 12.50`       |

- CLP never shows decimals; fractions are rounded.
- UF shows 2 decimals by default; pass another number for more (UF rates are often agreed with up to 4).
- A non-breaking space keeps `UF` and the amount on one line.
- `null`, `undefined` and `NaN` show as an empty string.
- `formatClp(value, locale)` and `formatUf(value, locale, decimals)` do the same in TypeScript.

For Chilean formatting, register the locale data once, for example in `main.ts`:

```ts
import { registerLocaleData } from '@angular/common';
import localeEsCl from '@angular/common/locales/es-CL';

registerLocaleData(localeEsCl);
```

## Source and issues

The library lives in the [consultores](https://github.com/petercinkler/consultores/tree/main/frontend/projects/ngx-chile) repository, where an invoicing app uses it. Report problems in its [issues](https://github.com/petercinkler/consultores/issues). Changes are listed in [CHANGELOG.md](https://github.com/petercinkler/consultores/blob/main/frontend/projects/ngx-chile/CHANGELOG.md).

## License

MIT
