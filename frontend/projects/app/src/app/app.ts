import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/** Root: the skip link (every page has a main#main landmark) and the router outlet. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: `
    <a class="skip-link" href="#main" i18n="@@shell.skipLink">Saltar al contenido principal</a>
    <router-outlet />
  `,
  styleUrl: './app.scss',
})
export class App {}
