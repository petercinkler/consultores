# ngx-chile

Angular helpers for Chilean business data: a RUT input with check-digit validation, and CLP and UF formatting. Built for Angular 22 and Angular Material 3.

## RUT input

```ts
import { NgxChileRut } from 'ngx-chile';

@Component({
  imports: [ReactiveFormsModule, MatFormFieldModule, NgxChileRut],
  template: `
    <mat-form-field>
      <mat-label>RUT</mat-label>
      <ngx-chile-rut formControlName="rut" />
      <mat-hint>12.345.678-5</mat-hint>
      @if (form.controls.rut.hasError('rutCheckDigit')) {
        <mat-error>El dígito verificador no coincide.</mat-error>
      }
    </mat-form-field>
  `,
})
```

- Formats while you type (`123456785` → `12.345.678-5`) and keeps the caret where you were typing.
- Accepts pasted RUTs with or without dots, with spaces, or with a lower-case `k`.
- The form value is the normalized RUT, such as `12345678-5`.
- Validates by itself. The errors are `rutFormat` (not shaped like a RUT) and `rutCheckDigit` (wrong check digit). Add `Validators.required` if the field is mandatory.
- Works with `<mat-form-field>` like `matInput`: the label points to the input, hints and errors are linked through `aria-describedby`, and `aria-invalid` and the disabled state follow the form control.

Without the component:

```ts
import { checkRut, formatRut, rutValidator } from 'ngx-chile';

checkRut('12.345.678-5'); // { valid: true, normalized: '12345678-5', formatted: '12.345.678-5', … }
checkRut('12.345.678-0'); // { valid: false, error: 'rutCheckDigit' }
new FormControl('', [Validators.required, rutValidator()]);
```

`{{ '12345678-5' | rut }}` shows `12.345.678-5`.

## Money

| Pipe                     | es-CL        | en           |
| ------------------------ | ------------ | ------------ |
| `{{ 1234567 \| clp }}`   | `$1.234.567` | `$1,234,567` |
| `{{ 12.5 \| uf }}`       | `UF 12,50`   | `UF 12.50`   |
| `{{ 12.3456 \| uf: 4 }}` | `UF 12,3456` | `UF 12.3456` |

The pipes use the app's `LOCALE_ID`. CLP never shows decimals. The plain functions `formatClp` and `formatUf` are exported too.

## Build

`npm run build:lib` from the workspace root. The output goes to `dist/ngx-chile`.
