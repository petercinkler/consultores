# Changelog

All notable changes to `ngx-chile`. Versions follow [semantic versioning](https://semver.org); while in 0.x, a minor version may change the API.

## 0.1.0

First release.

- `<ngx-chile-rut>` (`NgxChileRut`): RUT input for Angular Material form fields. Formats while typing, accepts pasted RUTs in any common shape, validates itself (`rutFormat`, `rutCheckDigit`) and keeps the normalized RUT (`12345678-5`) as the form value.
- `rutValidator()` for any form control.
- Pipes: `rut` (`12.345.678-5`), `clp` (`$1.234.567`) and `uf` (`UF 12,50`, decimals configurable). `clp` and `uf` follow `LOCALE_ID`.
- Functions: `checkRut`, `isValidRut`, `formatRut`, `cleanRut`, `formatPartialRut`, `computeRutCheckDigit`, `formatClp`, `formatUf`.
- Supports Angular 22 and Angular Material 22.
