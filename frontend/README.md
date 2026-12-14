# Consultores front end

An Angular 22 workspace with two projects:

- `projects/app`: the application (zoneless, standalone, Angular Material 3, compile-time i18n with es-CL as the source and English as the translation).
- `projects/ngx-chile`: the reusable library for Chilean formats (RUT, CLP, UF). The app imports it from source through a `tsconfig` path. `npm run build:lib` packages it for npm.

See the root [README](../README.md) for commands.
