# ngx-chile

Angular helpers for Chilean business data. Planned for phase 2:

- `rutValidator()`: RUT check-digit validation (modulo 11).
- `<ngx-chile-rut>` (`NgxChileRut`): RUT input component that formats while the user types. It is a `ControlValueAccessor` and a `MatFormFieldControl`.
- `RutPipe`, `ClpPipe`, `UfPipe`: display formatting.

Build it with `npm run build:lib`. The output goes to `dist/ngx-chile`.
