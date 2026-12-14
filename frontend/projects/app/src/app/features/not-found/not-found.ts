import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink, MatButtonModule],
  template: `
    <h1 i18n="@@notFound.heading">Página no encontrada</h1>
    <p i18n="@@notFound.body">La dirección que buscas no existe o fue movida.</p>
    <a mat-flat-button routerLink="/" i18n="@@notFound.back">Volver al inicio</a>
  `,
})
export class NotFound {}
